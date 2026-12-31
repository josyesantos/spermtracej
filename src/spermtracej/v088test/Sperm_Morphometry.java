package spermtracej.v088test;

import ij.*;
import ij.gui.*;
import ij.measure.*;
import ij.process.*;
import ij.plugin.filter.GaussianBlur;
import ij.plugin.tool.PlugInTool;
import ij.io.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.zip.*;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/** SpermTraceJ plugin for ImageJ 1.x. */
public class Sperm_Morphometry extends PlugInTool {
    static final class ProposalException extends IllegalArgumentException{
        private static final long serialVersionUID=1L;
        ProposalException(String message){super(message);}
    }
    static Sperm_Morphometry instance;
    JFrame frame; JLabel message,position; File projectFile; JComboBox<String> list;
    Map<Integer,List<Entry>> entries=new HashMap<Integer,List<Entry>>();
    Map<Integer,ImagePlus> known=new LinkedHashMap<Integer,ImagePlus>();
    List<Job> jobs=new ArrayList<Job>();int jobIndex=-1,referenceWidth=0,referenceHeight=0;Double sharedScale=null;JCheckBox sameScale;boolean batchFinished;
    private String recoverySession=UUID.randomUUID().toString();
    String projectPhase="",projectTreatment="";
    private Properties projectExtensions=new Properties();
    final Map<ImagePlus,String> loosePhases=new IdentityHashMap<>(),looseTreatments=new IdentityHashMap<>();
    SpeciesSettings speciesSettings=new SpeciesSettings();
    Map<Integer,Double> confirmed=new HashMap<Integer,Double>();
    final Map<Integer,ReportCalibration.ImageScope> looseScopes=new HashMap<>();
    ImagePlus active; Entry selected; boolean updating=false,axisEditing=false,drawHeadMode=false,pointerMode=false,contourEditing=false; ManualHeadDraft manualDraft; int calStep=0; double calX,calY; private int previousToolId=-1; private KeyEventDispatcher calibrationEscDispatcher; 
    public static class Entry { MeasurementPhase phase; public Roi roi; public int id; public String status="PENDENTE",method="clique_java_v1"; public double clickX,clickY; public double sensitivity=Double.NaN; public String detectionProfileId="",detectionProfileStatus=""; public int detectionProfileVersion=0; public String detectionSnapshot="",geometry=""; public double[] width=null; public double[] axis=null; public Entry(Roi r,int n,double x,double y){roi=r;id=n;clickX=x;clickY=y;} }
    public String getToolName(){return "SpermTraceJ Click Tool";}
    public String getToolIcon(){return "C06bO22bbCfffD77";}

    // Preserve the historical Java entry point for explicit calls.
    @Override public void run(String arg){OpenSpermTraceJ.requestOpen();}

    static void openConsole(){
        // All requests are serialized on the Swing event thread.
        if(instance==null)instance=new Sperm_Morphometry();
        instance.showConsole();
    }

    private void showConsole(){
        if(frame==null){
            activateClickTool();
            panel();
            return;
        }
        boolean reopening=!frame.isVisible()&&!workspace.expanded;
        if(workspace.expanded)workspace.toggleExpanded();
        if(reopening)ui.expandProjectOnOpen();
        frame.setVisible(true);
        frame.setExtendedState(Frame.NORMAL);
        workspace.restoreLayout();
        activateClickTool();
    }

    final EditHistory history=new EditHistory(this);
    boolean widthEditing;
    SpermPanel ui;
    PhotoWorkspace workspace;
    final ColorPreview preview=new ColorPreview();
    private javax.swing.Timer autosaveTimer;
    private volatile boolean autosaveDirty;
    private volatile long autosaveRevision;
    private final AtomicBoolean autosaveWriting=new AtomicBoolean(false);
    private final ExecutorService autosaveWriter=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"SpermTraceJ-recovery");t.setDaemon(true);return t;});
    private volatile Future<?> autosaveTask;
    static final int AUTOSAVE_INTERVAL_MS=5*60*1000;
    private String lastAutosaveError="";private long lastAutosaveErrorAt=0;
    volatile boolean saving;
    private final Deque<String> debugLines=new ArrayDeque<String>();
    private static final String RELEASE=SpermPanel.RELEASE;
    void panel(){
        frame=new JFrame("SpermTraceJ  ·  "+RELEASE);PluginWindowIcon.apply(frame);
        workspace=new PhotoWorkspace(this);
        ui=new SpermPanel(this);
        ui.render();
        history.install();
        frame.setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter(){
            public void windowClosing(WindowEvent e){if(autosaveDirty)autosaveNow(true);finishAutosave();ui.closeDrawer();preview.reset();workspace.release();}
        });
        ImagePlus current=WindowManager.getCurrentImage();
        if(current!=null&&current.getBitDepth()==24)active=current;
        ImageJ fiji=IJ.getInstance();
        if(fiji!=null){
            Rectangle monitor=fiji.getGraphicsConfiguration().getBounds();
            frame.setLocation(monitor.x+monitor.width/2,monitor.y+monitor.height/2);
        }
        frame.setVisible(true);
        updatePosition();
        workspace.arrange(false);
        startAutosave();
        SwingUtilities.invokeLater(this::offerRecovery);
    }
    void startCalibration(){
        if(manualDrawBlocked())return;
        if(calStep>0){cancelCalibration(true);return;}
        if(pendingEntry(active)!=null){
            if(WindowManager.getCurrentImage()!=active||contourEditing){resumeReview(WindowManager.getCurrentImage());return;}
            resumeReview(active);
        }
        if(axisEditing){say(lineHint());return;}
        clearManualDraft();pointerMode=false;if(ui!=null)ui.setPointerButton(false);
        Toolbar tb=Toolbar.getInstance();previousToolId=tb==null?-1:Toolbar.getToolId();
        calStep=1;setCalibrationButton(true);installCalibrationEscape();
        try{activateClickTool();say(UiText.get("Clique na primeira extremidade da barra de escala."));}
        catch(Exception ex){cancelCalibration(false);throw ex;}
    }
    private void installCalibrationEscape(){
        removeCalibrationEscape();calibrationEscDispatcher=e->{if(calStep>0&&e.getID()==KeyEvent.KEY_PRESSED&&e.getKeyCode()==KeyEvent.VK_ESCAPE){cancelCalibration(true);e.consume();return true;}return false;};
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(calibrationEscDispatcher);
    }
    private void removeCalibrationEscape(){if(calibrationEscDispatcher!=null){KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(calibrationEscDispatcher);calibrationEscDispatcher=null;}}
    private void setCalibrationButton(boolean active){if(ui!=null)ui.setCalibrationActive(active);}
    private void restorePreviousTool(){Toolbar tb=Toolbar.getInstance();if(tb!=null&&previousToolId>=0&&previousToolId<tb.getNumTools()){tb.setTool(previousToolId);}previousToolId=-1;}
    void cancelCalibration(boolean announce){if(calStep==0)return;calStep=0;removeCalibrationEscape();setCalibrationButton(false);restorePreviousTool();if(announce)say(UiText.get("Calibração cancelada; calibração anterior preservada."));}
    private void calibrationFinished(){calStep=0;removeCalibrationEscape();setCalibrationButton(false);restorePreviousTool();}
    public void activateClickTool(){
        Toolbar tb=Toolbar.getInstance();if(tb==null)throw new IllegalStateException(UiText.get("A barra do ImageJ não está disponível"));int id=tb.getToolId(getToolName());if(id<0){Toolbar.addPlugInTool(this);id=tb.getToolId(getToolName());}if(id<0)throw new IllegalStateException(UiText.get("Não foi possível ativar Morfometria Espermática"));tb.setTool(id);if(Toolbar.getToolId()!=id)throw new IllegalStateException(UiText.get("A ferramenta de clique não ficou ativa"));
    }
    void detectionGuide(String text){
        batchFinished=false;
        if(ui!=null)ui.updateGuide(text,true);
        IJ.showStatus(text);
    }
    String manualRoute(){
        return PortableProjects.t(" Use Desenhar cabeça para medir manualmente."," Use Draw head for manual measurement.");
    }
    String detectionBlock(ImagePlus im){
        if(im==null)return UiText.get("Abra uma imagem primeiro.");
        if(im.getBitDepth()!=24||im.getStackSize()!=1)return UiText.get("Use uma imagem RGB única, sem pilha. O arquivo original JPG é adequado.");
        if(speciesSettings.geometry()==HeadGeometry.MANUAL)
            return (speciesSettings.profileVersion<=0?PortableProjects.t("Sem perfil em uso.","No profile in use."):
                PortableProjects.t("Morfotipo do perfil em uso sem estratégia automática. Salve e use a revisão com morfotipo compatível.","In-use profile has no automatic strategy. Save and use the revision with a supported head shape."))+manualRoute();
        String reason=speciesSettings.automaticProfileBlockReason();
        if(LegacyProfileGate.matches(speciesSettings.profileId)||!SpeciesSettings.verifiable(speciesSettings.snapshot()))
            return reason+manualRoute();
        Map<String,Double> values=speciesSettings.activeParameters().v;
        String invalid=DetectionProfiles.invalid(values);
        if(!invalid.isEmpty()){
            for(String key:DetectionProfiles.DIMENSIONS)invalid=invalid.replace(key,ParameterLabels.label(key));
            return PortableProjects.t("Limite inválido. ","Invalid limit. ")+invalid+"."+manualRoute();
        }
        if(!speciesSettings.parameters.guidance.isEmpty()){
            if(!Guidance.matches(speciesSettings)||!AssistedEdge.technical(speciesSettings.parameters))return Guidance.invalid()+manualRoute();
        }else if(!DetectionProfiles.completeDimensions(values)){
            int count=0;
            for(String key:DetectionProfiles.DIMENSIONS)if(values.get(key)!=null)count++;
            return PortableProjects.t("Sem proposta automática. Perfil v","No automatic proposal. Profile v")+speciesSettings.profileVersion+
                PortableProjects.t(" com "," has ")+count+PortableProjects.t(" de 8 limites. Complete e confirme a nova versão."," of 8 limits. Complete and confirm the new version.")+manualRoute();
        }
        if(reason!=null)return reason+manualRoute();
        ReportCalibration.Decision scale=calibrationFor(im);
        if(!scale.valid())return (scale.origin==ReportCalibration.CONFLICT?scale.detail():
            PortableProjects.t("Confirme a calibração da imagem antes da detecção.","Confirm image calibration before detection."))+manualRoute();
        return null;
    }
    // Review belongs to the image. A restored job need not have a selection.
    Entry pendingEntry(ImagePlus image){
        if(image==null)return null;
        List<Entry> rows=entries.get(image.getID());
        if(rows==null)return null;
        if(image==active&&selected!=null&&"PENDENTE".equals(selected.status)&&rows.contains(selected))return selected;
        for(Entry row:rows)if("PENDENTE".equals(row.status))return row;
        return null;
    }
    String reviewHint(Entry row){
        String id=Integer.toString(row.id);
        String source=DetectionProfiles.Parameters.fromSnapshot(row.detectionSnapshot).guidance;
        String prefix=source.isEmpty()?"":Guidance.summary(source,false)+" · ";
        if(row!=selected)return PortableProjects.t("Cabeça "+id+" pendente. Selecione-a para revisar.","Head "+id+" pending. Select it for review.");
        return prefix+PortableProjects.t("Cabeça "+id+" PENDENTE. Aceite, edite ou descarte antes de continuar.",
            "Head "+id+" PENDING. Accept, edit or discard before continuing.")+
            (Double.isInfinite(row.sensitivity)?PortableProjects.t(" Variação indisponível • falha em clique deslocado."," Variation unavailable • shifted click failed."):row.sensitivity>.10?UiText.get(" ATENÇÃO: sensível à posição do clique."):"");
    }
    boolean resumeReview(ImagePlus target){
        if(manualDrawBlocked())return true;
        if(axisEditing){say(lineHint());return true;}
        Entry row=pendingEntry(active);
        if(row!=null&&target!=active){
            detectionGuide(PortableProjects.t("Volte à imagem com a revisão pendente antes de continuar.",
                "Return to the image with the pending review before continuing."));return true;
        }
        row=pendingEntry(target);
        if(row==null)return false;
        clearManualDraft();pointerMode=false;cancelCalibration(false);
        if(ui!=null)ui.setPointerButton(false);
        if(active!=target||selected!=row){
            capturePending();active=target;selected=row;contourEditing=false;
            active.setRoi((Roi)row.roi.clone());refresh();showLines();
        }
        detectionGuide(reviewHint(row));return true;
    }

    // Only in memory. Recompute eligibility instead of caching translated panel text.
    private Integer guideImage;
    private List<Object> failureContext;
    private String failureKey;
    private boolean phaseCancelled;
    private List<Object> context(ImagePlus im){
        return Arrays.<Object>asList(im.getID(),speciesSettings.profileId,speciesSettings.profileVersion,
            speciesSettings.snapshot(),speciesSettings.geometry(),calibrationFor(im).scale,
            calibrated(im),projectPhase,overrideFor(im),preview.amount(im,0),preview.amount(im,1),preview.amount(im,2));
    }
    private void beginGuide(ImagePlus image){
        guideImage=image==null?null:image.getID();failureContext=null;failureKey=null;phaseCancelled=false;
    }
    private String failureText(){
        if(phaseCancelled)return PortableProjects.t("Sem proposta. Clique novamente para confirmar a fase.","No proposal. Click again to confirm the phase.")+manualRoute();
        return UiText.get("Sem proposta: ")+UiText.get(failureKey)+"."+manualRoute();
    }
    String reviewOrDetectionHint(){
        Entry row=pendingEntry(active);
        if(row!=null){beginGuide(null);return reviewHint(row);}
        if(active==null||guideImage==null||active.getID()!=guideImage){beginGuide(null);return null;}
        String reason=detectionBlock(active);
        if(reason!=null){failureContext=null;return reason;}
        if(failureContext!=null&&failureContext.equals(context(active)))return failureText();
        failureContext=null;
        return null;
    }
    void newHead(){
        cancelCalibration(false);
        ImagePlus now=WindowManager.getCurrentImage();
        if(resumeReview(now))return;
        clearManualDraft();pointerMode=false;contourEditing=false;
        if(ui!=null)ui.setPointerButton(false);
        if(now!=null&&now!=active){capturePending();active=now;selected=null;refresh();if(workspace!=null)workspace.arrange(false);}
        beginGuide(now);
        String reason=detectionBlock(now);
        if(reason!=null){detectionGuide(reason);return;}
        activateClickTool();
        if(!speciesSettings.parameters.guidance.isEmpty()){
            detectionGuide(Guidance.summary(speciesSettings.parameters.guidance,false)+PortableProjects.t(". Clique no centro da cabeça.",". Click the head center."));return;
        }
        detectionGuide(PortableProjects.t("Detecção com limites. Clique no centro da cabeça para revisar a proposta.","Detection with limits. Click the head center to review the proposal."));
    }
    static final class CalibrationInput{final double input,micrometers;final String unit;CalibrationInput(double v,String u,double um){input=v;unit=u;micrometers=um;}}
    private CalibrationInput askCalibrationLength(double pixels){
        final CalibrationInput[] answer={null};
        JDialog d=new JDialog(frame,UiText.get("Comprimento da barra"),Dialog.ModalityType.APPLICATION_MODAL);PluginWindowIcon.apply(d);
        JPanel root=new JPanel(new BorderLayout(8,8));root.setBorder(new javax.swing.border.EmptyBorder(12,14,12,14));root.setBackground(ui.color(0));
        JPanel form=new JPanel(new GridBagLayout());form.setOpaque(false);GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(4,4,4,4);c.fill=GridBagConstraints.HORIZONTAL;
        JTextField length=new JTextField("25",10);length.setFont(ui.font(13,false));JComboBox<String> units=new JComboBox<String>(new String[]{"nm","µm","mm","cm"});units.setSelectedItem("µm");units.setFont(ui.font(13,false));
        JLabel converted=ui.secondaryLabel("",12,false);JLabel px=ui.secondaryLabel("",12,false);
        c.gridx=0;c.gridy=0;form.add(ui.label(UiText.get("Comprimento conhecido"),12,true),c);c.gridx=1;form.add(length,c);c.gridx=2;form.add(units,c);
        c.gridx=0;c.gridy=1;c.gridwidth=3;form.add(converted,c);c.gridy=2;form.add(px,c);root.add(form,BorderLayout.CENTER);
        Runnable update=()->{try{double n=Double.parseDouble(length.getText().trim().replace(',','.'));double um=n*unitFactor(String.valueOf(units.getSelectedItem()));if(!(n>0)||!Double.isFinite(um))throw new NumberFormatException();converted.setText(UiText.get("Comprimento convertido: ")+String.format(Locale.ROOT,"%.9g µm",um));px.setText(UiText.get("Tamanho do pixel: ")+String.format(Locale.ROOT,"%.9g µm/pixel",um/pixels));}catch(Exception ex){converted.setText(UiText.get("Informe um comprimento positivo e válido."));px.setText("");}};
        length.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){update.run();}public void removeUpdate(javax.swing.event.DocumentEvent e){update.run();}public void changedUpdate(javax.swing.event.DocumentEvent e){update.run();}});units.addActionListener(e->update.run());update.run();
        JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));buttons.setOpaque(false);JButton cancel=ui.action("calibration-cancel",UiText.get("Cancelar"),"lucide/circle-x",false,()->d.dispose());JButton ok=ui.action("calibration-confirm",UiText.get("Confirmar"),"lucide/check",true,()->{try{double n=Double.parseDouble(length.getText().trim().replace(',','.'));String u=String.valueOf(units.getSelectedItem());double um=n*unitFactor(u);if(!(n>0)||!Double.isFinite(n)||!(um>0)||!Double.isFinite(um))throw new NumberFormatException();answer[0]=new CalibrationInput(n,u,um);d.dispose();}catch(Exception ex){IJ.error(UiText.get("Informe um comprimento positivo e válido."));}});buttons.add(cancel);buttons.add(ok);root.add(buttons,BorderLayout.SOUTH);d.setContentPane(root);d.getRootPane().setDefaultButton(ok);d.pack();d.setLocationRelativeTo(frame);d.setVisible(true);return answer[0];
    }
    static double unitFactor(String unit){if("nm".equals(unit))return .001;if("µm".equals(unit)||"um".equals(unit))return 1;if("mm".equals(unit))return 1000;if("cm".equals(unit))return 10000;throw new IllegalArgumentException("Unsupported calibration unit");}
    interface Action {void run() throws Exception;}
    JButton button(JPanel p,String name,Action action){JButton b=new JButton(name);b.addActionListener(e->{try{action.run();}catch(Exception ex){IJ.error("SpermTraceJ",ex.getMessage());}});p.add(b);return b;}
    void say(String s){
        String lower=s==null?"":s.toLowerCase(Locale.ROOT);
        if(lower.startsWith("fim da fila")||lower.startsWith("end of queue"))batchFinished=true;
        else if(s!=null)batchFinished=false;
        if(ui!=null)ui.updateGuide(s);IJ.showStatus(s);
    }
    static int nextHeadId(List<Entry> entries){
        int max=0;
        for(Entry entry:entries)max=Math.max(max,entry.id);
        if(max<Integer.MAX_VALUE)return max+1;
        Set<Integer> used=new HashSet<>();
        for(Entry entry:entries)used.add(entry.id);
        int candidate=1;
        while(used.contains(candidate))candidate++;
        return candidate;
    }
    List<Entry> objects(ImagePlus imp){known.put(imp.getID(),imp);List<Entry> a=entries.get(imp.getID());if(a==null){a=new ArrayList<Entry>();entries.put(imp.getID(),a);}return a;}
    boolean imageReady(ImagePlus imp){if(imp==null){IJ.error(UiText.get("Abra uma imagem primeiro."));return false;}if(imp.getBitDepth()!=24||imp.getStackSize()!=1){IJ.error(UiText.get("Use uma imagem RGB única, sem pilha. O arquivo original JPG é adequado."));return false;}return true;}
    public void mousePressed(ImagePlus imp,MouseEvent e){
        if(saving)return;
        if(drawHeadMode&&e.getButton()==MouseEvent.BUTTON1){
            e.consume();
            if(manualDraft.image!=imp){say(manualReturnHint());return;}
            if(!imageReady(imp))return;
            manualDraft.press(drawPoint(imp,e),e.isShiftDown(),1000/imp.getCanvas().getMagnification());
            return;
        }
        if(e.getButton()!=MouseEvent.BUTTON1)return;
        if(calStep==0&&!pointerMode&&(imp==null||imp.getBitDepth()!=24||imp.getStackSize()!=1)){
            beginGuide(imp);detectionGuide(detectionBlock(imp));return;
        }
        if(!imageReady(imp))return;if(axisEditing){say(lineHint());return;}
        double x=imp.getCanvas().offScreenXD(e.getX()),y=imp.getCanvas().offScreenYD(e.getY());e.consume();
        if(calStep>0){
            if(active!=imp&&(pendingEntry(active)!=null||pendingEntry(imp)!=null)){
                cancelCalibration(false);resumeReview(imp);return;
            }
            if(calStep==1){if(active!=imp)selected=null;active=imp;refresh();calX=x;calY=y;calStep=2;say(UiText.get("Agora clique na outra extremidade da MESMA barra."));return;}
            if(active!=imp){cancelCalibration(false);say(UiText.get("A imagem mudou. Recomece a calibração."));return;}
            double distance=Math.hypot(x-calX,y-calY);calibrationFinished();
            if(!(distance>0)||!Double.isFinite(distance)){IJ.error(UiText.get("A linha de calibração tem comprimento inválido."));return;}
            CalibrationInput input=askCalibrationLength(distance);if(input==null)return;
            double um=input.micrometers,scale=um/distance;if(!(um>0)||!Double.isFinite(um)||!(scale>0)||!Double.isFinite(scale)){IJ.error(UiText.get("Comprimento ou resultado de calibração inválido."));return;}
            int scope=confirmCalibration(imp,scale);
            if(scope<0)return;
            applyCalibration(imp,scale,input.input,input.unit,um,distance,scope==1);
            String scopeMessage=scope==1?PortableProjects.t("Escala de lote declarada: ","Batch scale declared: "):
                UiText.get("Calibração local registrada: ");
            say(scopeMessage+IJ.d2s(scale,7)+UiText.get(" µm/pixel. Clique em Nova cabeça."));return;
        }
        if(pointerMode){pointerSelect(imp,x,y);return;}
        if(resumeReview(imp))return;
        if(active!=imp){capturePending();active=imp;selected=null;refresh();}
        beginGuide(imp);
        try{
            String blocked=detectionBlock(imp);
            if(blocked!=null){detectionGuide(blocked);return;}
            debug("Nova proposta de contorno iniciada");
            double pixelSize=calibrationFor(imp).scale;
            HeadGeometry strategy=speciesSettings.geometry();
            MeasurementPhase phase=proposalPhase(imp,strategy,pixelSize);
            if(phase==null)return;
            if(resumeReview(imp))return;
            boolean postCooling="post-cooling".equals(phase.family);
            ProposalPass pass=new ProposalPass();
            ImagePlus analyzed=preview.correctedCopy(imp);Roi roi;double sensitivity;
            DetectionProfiles.Parameters activeParameters=new DetectionProfiles.Parameters(speciesSettings.activeParameters().v);activeParameters.guidance=speciesSettings.parameters.guidance;activeParameters.v.put("geometry.v1",(double)strategy.ordinal());try{roi=propose(analyzed,x,y,pixelSize,postCooling,activeParameters,pass);String issue=OutlineMeasurements.geometryIssue(roi,imp.getWidth(),imp.getHeight());
                if(issue!=null)throw new ProposalException(issue);
                sensitivity=clickSensitivity(analyzed,x,y,roi,pixelSize,postCooling,activeParameters);}
            finally{if(analyzed!=imp)analyzed.close();}
            if(active!=imp)selected=null;active=imp;contourEditing=false;EditHistory.Step before=history.new Step();selected=new Entry(roi,nextHeadId(objects(imp)),x,y);selected.method=preview.amount(imp,0)!=0||preview.amount(imp,1)!=0||preview.amount(imp,2)!=0?"borda_morfometria_v3_fundo_local_ajuste_cor":"borda_morfometria_v3_fundo_local";if(!activeParameters.guidance.isEmpty())selected.method+="_"+Guidance.read(activeParameters.guidance).getProperty("algorithm");selected.sensitivity=sensitivity;selected.detectionProfileId=speciesSettings.profileId;selected.detectionProfileStatus=speciesSettings.profileStatus;selected.detectionProfileVersion=speciesSettings.profileVersion;selected.detectionSnapshot=activeParameters.snapshot();selected.phase=phase.applied(pass.second);selected.geometry=strategy.name();objects(imp).add(selected);before.created=selected;history.push(before);scheduleAutosave();debug("Nova proposta de contorno: "+selected.method);imp.setRoi((Roi)roi.clone());refresh();showLines();
            detectionGuide((activeParameters.guidance.isEmpty()?"":Guidance.summary(activeParameters.guidance,false)+" · ")+UiText.get("Proposta PENDENTE. Amplie com + e confira. Use Aceitar, Editar ou Descartar.")+(Double.isInfinite(selected.sensitivity)?PortableProjects.t(" Variação indisponível • falha em clique deslocado."," Variation unavailable • shifted click failed."):selected.sensitivity>.10?UiText.get(" ATENÇÃO: sensível à posição do clique."):""));
        }catch(ProposalException ex){reportProposalFailure(ex);}
        catch(Exception ex){debugError("detecção do contorno",ex);detectionGuide(PortableProjects.t("Falha inesperada na detecção. Consulte o registro.","Unexpected detection failure. Check the log.")+manualRoute());}
    }
    void reportProposalFailure(ProposalException error){
        debug("Proposal refused · "+Guidance.summary(speciesSettings.parameters.guidance,false)+" · "+error.getMessage());
        if(active!=null)failureContext=context(active);
        failureKey=UiText.messageKey(error.getMessage());detectionGuide(failureText());
    }
    private static Point drawPoint(ImagePlus image,MouseEvent event){
        ImageCanvas c=image.getCanvas();
        return new Point((int)Math.round(c.offScreenXD(event.getX())*1000),
                         (int)Math.round(c.offScreenYD(event.getY())*1000));
    }
    public void mouseDragged(ImagePlus imp,MouseEvent e){
        if(saving||IJ.spaceBarDown()||manualDraft==null||manualDraft.image!=imp)return;
        e.consume();
        if(manualDraft.inGesture())manualDraft.drag(drawPoint(imp,e));
    }
    public void mouseReleased(ImagePlus imp,MouseEvent e){
        if(saving||manualDraft==null||manualDraft.image!=imp||e.getButton()!=MouseEvent.BUTTON1)return;
        if(IJ.spaceBarDown()){
            if(manualDraft.inGesture()){manualDraft.pause();say(manualHint());}
            return;
        }
        e.consume();
        if(manualDraft.inGesture()&&manualDraft.release(drawPoint(imp,e)))finishDrawnHead(imp);
    }
    void togglePointer(){
        cancelCalibration(false);if(resumeReview(WindowManager.getCurrentImage()))return;
        if(axisEditing){say(lineHint());return;}clearManualDraft();contourEditing=false;pointerMode=!pointerMode;
        ui.setPointerButton(pointerMode);activateClickTool();debug(pointerMode?"Pointer ativado":"Pointer desativado");
        say(pointerMode?UiText.get("Pointer ativo. Clique dentro de uma célula já medida para selecioná-la."):UiText.get("Pointer desativado. Clique na imagem para propor uma cabeça."));
    }
    private void pointerSelect(ImagePlus image,double x,double y){
        if(resumeReview(image))return;
        if(selected!=null&&"PENDENTE".equals(selected.status)){say(UiText.get("Aceite ou descarte a edição pendente antes de selecionar outra célula."));return;}
        List<Entry> cells=objects(image);Entry hit=null;
        for(int i=cells.size()-1;i>=0;i--){Entry candidate=cells.get(i);if(!"DESCARTADO".equals(candidate.status)&&inside(candidate.roi.getFloatPolygon(),x,y)){hit=candidate;break;}}
        if(hit==null){say(UiText.get("Nenhuma célula medida nesse ponto. Clique dentro do contorno."));return;}
        if(active!=image){capturePending();active=image;jobIndex=indexOf(image);workspace.arrange(false);}
        selected=hit;contourEditing=false;image.setRoi((Roi)hit.roi.clone());showLines();refresh();debug("Célula existente selecionada pelo Pointer");
        say(UiText.get("Cabeça ")+hit.id+UiText.get(" selecionada. Use Editar contorno, comprimento ou largura."));
    }
    private int indexOf(ImagePlus image){for(int i=0;i<jobs.size();i++)if(jobs.get(i).image==image)return i;return jobIndex;}
    private String manualReturnHint(){
        return PortableProjects.t("Volte à imagem do desenho. Termine o rascunho ou use Cancelar desenho (Esc).",
            "Return to the drawing image. Finish the draft or use Cancel drawing (Esc).");
    }
    String manualHint(){
        if(manualDraft!=null&&manualDraft.editing())return manualDraft.issue+" · "+PortableProjects.t(
            "Arraste vértices. Shift + arraste para continuar. Backspace recua. Enter verifica. Use Cancelar desenho (Esc) ou Reiniciar desenho.",
            "Drag vertices. Shift-drag to extend. Backspace steps back. Enter checks. Use Cancel drawing (Esc) or Restart drawing.");
        return PortableProjects.t("Desenhe a borda e solte para fechar. Esc cancela.",
                                  "Trace the boundary and release to close. Esc cancels.");
    }
    boolean manualDrawBlocked(){
        if(manualDraft==null||!manualDraft.hasPoints())return false;
        say(active==manualDraft.image?manualHint():manualReturnHint());
        return true;
    }
    void clearManualDraft(){
        if(manualDraft!=null)manualDraft.close();
        manualDraft=null;drawHeadMode=false;
    }
    void cancelManualDraft(){
        if(manualDraft==null)return;
        clearManualDraft();
        pointerMode=true;
        refresh();
        String message=PortableProjects.t("Desenho cancelado. Clique dentro de uma cabeça medida para selecionar.",
            "Drawing canceled. Click inside a measured head to select it.");
        if(ui!=null)ui.updateGuide(message,true);
        IJ.showStatus(message);
    }
    void restartManualDraft(){
        // Keep the draft if the current image cannot start a drawing.
        ImagePlus image=WindowManager.getCurrentImage();
        if(!imageReady(image==null?active:image))return;
        clearManualDraft();
        startDrawHead();
    }
    void manualBackspace(){
        if(manualDraft!=null){manualDraft.removeLast();say(manualHint());}
    }
    void startDrawHead(){
        cancelCalibration(false);
        if(axisEditing){say(lineHint());return;}
        ImagePlus image=WindowManager.getCurrentImage();if(image==null)image=active;if(!imageReady(image))return;
        if(manualDraft!=null&&manualDraft.hasPoints()){
            if(manualDraft.image==image){activateClickTool();say(manualHint());}
            else say(manualReturnHint());
            return;
        }
        if(resumeReview(image))return;
        clearManualDraft();
        beginGuide(null);active=image;selected=null;contourEditing=false;pointerMode=false;
        manualDraft=new ManualHeadDraft(image);drawHeadMode=true;
        if(ui!=null)ui.setPointerButton(false);
        clearLines(image);image.deleteRoi();activateClickTool();
        say(manualHint());
    }
    void finishDrawnHead(ImagePlus image){
        if(manualDraft==null||manualDraft.image!=image||manualDraft.inGesture())return;
        List<Point> points=manualDraft.points();
        if(points.size()<8){
            retainManualDraft(UiText.get("Traçado curto demais. Tente desenhar a volta completa da cabeça."));
            return;
        }
        String geometry=OutlineMeasurements.geometryIssue(manualDraft.outline(),image.getWidth(),image.getHeight());
        if(geometry!=null){retainManualDraft(geometry);return;}
        Roi roi=ManualHeadDraft.smoothed(points);
        OutlineMeasurements result=OutlineMeasurements.resolve(roi,null,null,image.getWidth(),image.getHeight(),1);
        if(result.issue()!=null){retainManualDraft(result.issue());return;}
        if(result.lines[8]<5||result.lines[9]<3){retainManualDraft(UiText.get("Contorno muito pequeno para medir."));return;}

        clearManualDraft();
        EditHistory.Step before=history.new Step();
        selected=new Entry(roi,nextHeadId(objects(image)),roi.getBounds().getCenterX(),roi.getBounds().getCenterY());
        selected.detectionProfileId="manual";selected.detectionProfileStatus="manual";
        selected.method="desenho_manual_polinomial";selected.sensitivity=Double.NaN;contourEditing=false;
        objects(image).add(selected);before.created=selected;history.push(before);active=image;
        image.setRoi((Roi)roi.clone());scheduleAutosave();refresh();showLines();activateClickTool();
        say(UiText.get("Polígono criado a partir do desenho. Confira contorno, comprimento e largura e clique em Aceitar edição."));
    }
    private void retainManualDraft(String issue){
        manualDraft.refuse(issue);
        say(manualHint());
    }
    boolean createNewProject()throws Exception{
        if(manualDrawBlocked())return false;
        if(axisEditing){say(lineHint());return false;}
        boolean hasSession=!jobs.isEmpty()||!known.isEmpty();
        if(hasSession){
            String[] choices={UiText.get("Salvar e criar novo"),UiText.get("Descartar sessão atual"),UiText.get("Cancelar")};
            int choice=JOptionPane.showOptionDialog(frame,UiText.get("Como deseja fechar o projeto atual antes de criar outro?"),UiText.get("Criar novo projeto"),JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,choices,choices[0]);
            if(choice<0||choice==2)return false;
            if(choice==0){boolean needsDialog=projectFile==null;saveProject();if(needsDialog&&projectFile==null)return false;}
        }
        SpeciesSettings nextSettings=speciesSettings.forNewProject();MeasurementPhase.Controls phases=new MeasurementPhase.Controls("",null,null);if(!nextSettings.edit(ui,UiText.english,phases))return false;
        if(active!=null&&containsImage(jobs,active))workspace.closePhotoWindow(active);
        finishAutosave();
        preview.reset();jobs.clear();entries.clear();known.clear();confirmed.clear();looseScopes.clear();history.histories.clear();history.redos.clear();
        active=null;selected=null;jobIndex=-1;projectFile=null;referenceWidth=referenceHeight=0;sharedScale=null;axisEditing=false;pointerMode=false;contourEditing=false;clearManualDraft();cancelCalibration(false);
        projectPhase=phases.projectId();projectTreatment=phases.treatment();projectExtensions.clear();loosePhases.clear();looseTreatments.clear();speciesSettings=nextSettings;if(ui!=null)ui.setPointerButton(false);clearRecovery();recoverySession=UUID.randomUUID().toString();autosaveDirty=false;autosaveRevision++;refresh();updatePosition();debug("Novo projeto iniciado");
        say(UiText.get("Projeto novo criado. Abra uma pasta para adicionar imagens."));
        return true;
    }
    void editProjectSpecies(){
        ImagePlus image=WindowManager.getCurrentImage();
        if(image==null)image=active;
        editProjectSpecies(image);
    }
    void editProjectSpecies(ImagePlus image){
        Job job=image==null?null:jobFor(image);
        String identity=image==null?null:(job==null?originalName(image)+" (#"+image.getID()+")":job.path+" ["+(jobs.indexOf(job)+1)+"]");
        MeasurementPhase.Controls phases=new MeasurementPhase.Controls(projectPhase,overrideFor(image),identity,projectTreatment,
                job==null?looseTreatments.get(image):job.treatmentOverride);
        SpeciesSettings updated=speciesSettings.copy();
        if(!updated.edit(ui,UiText.english,phases))return;
        projectPhase=phases.projectId();projectTreatment=phases.treatment();
        if(image!=null){
            String treatment=phases.treatmentOverride();
            if(job!=null)job.treatmentOverride=treatment;
            else if(treatment==null)looseTreatments.remove(image);
            else{objects(image);looseTreatments.put(image,treatment);}
            if(job!=null)job.phaseOverride=phases.override();
            else if(phases.override()==null)loosePhases.remove(image);
            else{objects(image);loosePhases.put(image,phases.override());}
        }
        speciesSettings=updated;autosaveDirty=true;scheduleAutosave();updatePosition();say(UiText.get("Configurações do projeto atualizadas; as medições existentes foram preservadas."));
    }
    synchronized void debug(String event){
        String stamp=new java.text.SimpleDateFormat("HH:mm:ss").format(new Date());debugLines.addLast(stamp+"  "+event);while(debugLines.size()>400)debugLines.removeFirst();
        if(ui!=null)ui.refreshDebug();
    }
    synchronized void debugError(String phase,Throwable error){
        String home=System.getProperty("user.home","");Throwable current=error;int cause=0;
        while(current!=null&&cause++<12){
            String message=current.getMessage();if(message!=null&&!home.isEmpty())message=message.replace(home,"~");
            String line="ERRO em "+phase+(cause>1?" (causa "+(cause-1)+")":"")+": "+current.getClass().getName()+(message==null?"":": "+message);
            debug(line);IJ.log(line);
            for(StackTraceElement frame:current.getStackTrace()){String trace="  at "+frame.toString();if(!home.isEmpty())trace=trace.replace(home,"~");debug(trace);IJ.log(trace);}
            current=current.getCause();
        }
    }
    synchronized String debugReport(){
        Runtime runtime=Runtime.getRuntime();long used=(runtime.totalMemory()-runtime.freeMemory())/(1024*1024),total=runtime.totalMemory()/(1024*1024),max=runtime.maxMemory()/(1024*1024);
        StringBuilder report=new StringBuilder();report.append("SpermTraceJ ").append(RELEASE).append("\nImageJ ").append(IJ.getVersion()).append("\nJava ").append(System.getProperty("java.version")).append("\nSO ").append(System.getProperty("os.name")).append(" ").append(System.getProperty("os.version")).append(" ( ").append(System.getProperty("os.arch")).append(" )\nMemória heap: ").append(used).append(" MB usados / ").append(total).append(" MB alocados / ").append(max).append(" MB máximos\nImagens na fila: ").append(jobs.size()).append("\nImagem ativa: ").append(active==null?"não":"sim").append("\nAutosave: ").append(autosaveDirty?"alterações pendentes":"sem alterações pendentes").append("\n\nEventos recentes\n");
        for(String line:debugLines)report.append(line).append('\n');return report.toString();
    }
    void setPixelSizeManually(){
        ImagePlus image=active;
        if(image==null){say(UiText.get("Abra uma imagem antes de definir o pixel size."));return;}
        ReportCalibration.Decision previous=calibrationFor(image);
        GenericDialog dialog=new GenericDialog(UiText.get("Pixel size manual"));
        dialog.addMessage(originalName(image)+" · "+previous.detail());
        dialog.addNumericField(UiText.get("Tamanho do pixel (µm/pixel)"),previous.valid()?previous.scale:0,9);
        dialog.showDialog();
        if(dialog.wasCanceled())return;
        double size=dialog.getNextNumber();
        if(!ReportStats.valid(size)){IJ.error(UiText.get("Informe um valor positivo de µm/pixel."));return;}
        int scope=confirmCalibration(image,size);
        if(scope<0)return;
        applyCalibration(image,size,size,"µm/px",size,1,scope==1);
        say(calibrationFor(image).detail());refresh();
    }

    private int confirmCalibration(ImagePlus image,double scale){
        String details=originalName(image)+"\n"+calibrationFor(image).detail()+"\n"+
            PortableProjects.t("Nova escala: ","New scale: ")+scale+" µm/px";
        details+="\n"+PortableProjects.t(
            "Aplicar à imagem registra uma exceção individual. As escalas das outras imagens permanecem.",
            "Apply to image records an individual exception. Other images retain their scales.");
        Object individual=PortableProjects.t("Aplicar à imagem","Apply to image");
        Object batch=PortableProjects.t("Revisar alcance do lote","Review batch scope");
        Object cancel=PortableProjects.t("Cancelar","Cancel");
        Object[] options=jobs.isEmpty()||sameScale==null?new Object[]{individual,cancel}:new Object[]{individual,batch,cancel};
        JTextArea text=new JTextArea(details,7,54);text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);
        int selected=JOptionPane.showOptionDialog(frame,new JScrollPane(text),PortableProjects.t("Confirmar calibração","Confirm calibration"),
                JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,options,cancel);
        if(selected<0||options[selected]==cancel)return -1;
        if(selected==1&&!confirmBatchScope(true,scale,image.getWidth(),image.getHeight()))return -1;
        return selected;
    }

    String batchScopePreview(boolean enabled,Double scale,int width,int height){
        StringBuilder lines=new StringBuilder(PortableProjects.t(
            "A declaração de lote altera somente a herança. Confirmações e exceções individuais permanecem.",
            "The batch declaration changes inheritance only. Individual confirmations and exceptions are kept."));
        lines.append("\n").append(PortableProjects.t("Confirme a mesma aquisição óptica para compartilhar a escala.",
            "Confirm the same optical acquisition before sharing the scale."));
        lines.append("\n").append(enabled?PortableProjects.t("Lote: ","Batch: ")+
                (scale==null?PortableProjects.t("Sem escala declarada","No declared scale"):scale+" µm/px ("+width+" × "+height+")"):
                PortableProjects.t("Lote desativado","Batch disabled")).append("\n");
        List<Job> previewJobs=new ArrayList<>(jobs);
        for(ImagePlus image:known.values())if(!containsImage(previewJobs,image)){
            Job loose=new Job(originalName(image));loose.image=image;
            loose.individualScope=looseScopes.get(image.getID());previewJobs.add(loose);
        }
        String[] groups={PortableProjects.t("Alteradas","Changed"),PortableProjects.t("Mantidas","Unchanged"),
                PortableProjects.t("Conflitos","Conflicts"),PortableProjects.t("Sem escala","Without scale")};
        StringBuilder[] byGroup=new StringBuilder[groups.length];
        int[] counts=new int[groups.length];
        for(int i=0;i<groups.length;i++)byGroup[i]=new StringBuilder();
        int index=0;
        for(Job job:previewJobs){
            Double individual=job.image==null?null:confirmed.get(job.image.getID());
            ReportCalibration.Decision before=ReportCalibration.forJob(job,job.image,individual,sharedScale,
                    sameScale.isSelected(),referenceWidth,referenceHeight,job.individualScope);
            ReportCalibration.Decision after=ReportCalibration.forJob(job,job.image,individual,scale,
                    enabled,width,height,job.individualScope);
            String earlier=before.detail(),next=after.detail();
            boolean same=earlier.equals(next);
            int group=after.origin==ReportCalibration.CONFLICT?2:!after.valid()?3:same?1:0;
            counts[group]++;
            byGroup[group].append(++index).append(". ").append(new File(job.path).getName()).append("\n");
            if(same)byGroup[group].append(next).append("\n");
            else byGroup[group].append(PortableProjects.t("Antes: ","Before: ")).append(earlier)
                    .append("\n").append(PortableProjects.t("Depois: ","After: ")).append(next).append("\n");
        }
        StringJoiner summary=new StringJoiner(" | ");
        for(int i=0;i<groups.length;i++)summary.add(groups[i]+": "+counts[i]);
        lines.append(summary).append("\n");
        for(int i=0;i<groups.length;i++)if(counts[i]>0)
            lines.append("\n").append(groups[i]).append("\n").append(byGroup[i]);
        return lines.toString();
    }

    boolean confirmBatchScope(boolean enabled,Double scale,int width,int height){
        JTextArea preview=new JTextArea(batchScopePreview(enabled,scale,width,height),16,65);
        preview.setEditable(false);preview.setCaretPosition(0);preview.setLineWrap(true);preview.setWrapStyleWord(true);
        return JOptionPane.showConfirmDialog(frame,new JScrollPane(preview),
                PortableProjects.t("Confirmar alcance do lote","Confirm batch scope"),
                JOptionPane.OK_CANCEL_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.OK_OPTION;
    }

    void applyCalibration(ImagePlus image,double scale,double input,String unit,double um,double pixels,boolean batch){
        if(!ReportStats.valid(scale)||!ReportCalibration.matches(scale,um/pixels))
            throw new IllegalArgumentException(PortableProjects.t("Calibração inválida.","Invalid calibration."));
        if(batch){
            if(sameScale==null||jobs.isEmpty())throw new IllegalStateException("No batch");
            sharedScale=scale;referenceWidth=image.getWidth();referenceHeight=image.getHeight();
            sameScale.setSelected(true);
        }else{
            setScale(image,scale);confirmed.put(image.getID(),scale);
            Job job=jobFor(image);
            if(job!=null){
                job.individualScope=ReportCalibration.ImageScope.confirm(job.individualScope,scale);
                job.savedCalibration=image.getLocalCalibration().copy();
                job.embeddedCalibration=ReportCalibration.Evidence.of(job.savedCalibration);
                job.confirmedScale=scale;job.cachedCal=job.savedCalibration.copy();
                job.calibrationInput=input;job.calibrationUnit=unit;job.calibrationUm=um;
                job.calibrationPixels=pixels;job.calibrationImageName=originalName(image);
            }else{
                looseScopes.put(image.getID(),ReportCalibration.ImageScope.confirm(looseScopes.get(image.getID()),scale));
                known.put(image.getID(),image);
            }
        }
        scheduleAutosave();updatePosition();
    }
    boolean showCells;
    static final String CELL_OVERLAY="ASMA_measured_cell_";
    void updateCellOverlay(){
        if(active==null)return;
        Overlay overlay=active.getOverlay();
        if(overlay==null&&!showCells)return;
        if(overlay==null)overlay=new Overlay();
        for(int i=overlay.size()-1;i>=0;i--){
            String name=overlay.get(i).getName();
            if(name!=null&&name.startsWith(CELL_OVERLAY))overlay.remove(i);
        }
        if(showCells){
            for(Entry cell:objects(active)){
                if(!"ACEITO".equals(cell.status))continue;
                Roi contour=(Roi)cell.roi.clone();
                contour.setName(CELL_OVERLAY+cell.id);
                contour.setStrokeColor(Color.green);
                contour.setFillColor(null);
                overlay.add(contour);
                Rectangle bounds=contour.getBounds();
                String number=Integer.toString(cell.id);
                Font font=new Font(Font.SANS_SERIF,Font.BOLD,13);
                int x=Math.min(bounds.x+bounds.width+2,Math.max(0,active.getWidth()-10*number.length()));
                int y=Math.max(0,Math.min(bounds.y,active.getHeight()-17));
                TextRoi label=new TextRoi(x,y,number,font);
                label.setName(CELL_OVERLAY+cell.id+"_label");
                label.setStrokeColor(Color.white);
                label.setFillColor(new Color(32,48,36));
                overlay.add(label);
            }
        }
        active.setOverlay(overlay);
    }
    void refresh(){if(frame!=null)frame.repaint();updateCellOverlay();updatePosition();if(list!=null&&active!=null){updating=true;list.removeAllItems();int chosen=-1,k=0;for(Entry o:objects(active)){list.addItem(UiText.get("Cabeça ")+o.id+" — "+UiText.status(o.status));if(o==selected)chosen=k;k++;}list.setSelectedIndex(chosen);updating=false;if(ui!=null)ui.refreshReview();}if(ui!=null){ui.refreshPixelSize();ui.updateGuide(null);}}
    void capturePending(){if(!axisEditing&&active!=null&&selected!=null&&selected.status.equals("PENDENTE")){Roi r=active.getRoi();if(r!=null&&r.isArea()&&r.getState()!=Roi.CONSTRUCTING&&r.getFloatPolygon().npoints>=3){selected.roi=(Roi)r.clone();}}}
    void chooseEntry(){if(manualDrawBlocked()){refresh();return;}if(axisEditing){say(lineHint());refresh();return;}capturePending();if(active==null||list.getSelectedIndex()<0)return;selected=objects(active).get(list.getSelectedIndex());frame.repaint();active.setRoi((Roi)selected.roi.clone());showLines();ui.refreshReview();if(active.getWindow()!=null)active.getWindow().toFront();say(UiText.get("Cabeça ")+selected.id+UiText.get(" selecionada. Editar coloca o contorno em revisão."));}
    boolean selectionReady(){if(manualDrawBlocked())return false;if(active==null||selected==null){say(UiText.get("Selecione ou proponha uma cabeça primeiro."));return false;}if(WindowManager.getCurrentImage()!=active){say(UiText.get("Ative a imagem da proposta antes de continuar."));return false;}return true;}
    void accept(){
        if(manualDraft!=null&&manualDraft.hasPoints()){
            ImagePlus image=manualDraft.image;
            if(WindowManager.getCurrentImage()!=image){say(manualReturnHint());return;}
            if(manualDraft.canFinish())finishDrawnHead(image);
            return;
        }
        if(!selectionReady()||selected.status.equals("DESCARTADO"))return;
        Roi r=active.getRoi();
        if(axisEditing){
            double[] edited;
            try{edited=editedLine();}catch(IllegalArgumentException invalid){say(invalid.getMessage());return;}
            history.checkpoint();
            if(widthEditing)selected.width=edited;
            else selected.axis=edited;
            r=selected.roi;
            axisEditing=false;widthEditing=false;
        }else{
            if(r==null||!r.isArea()||r.getState()==Roi.CONSTRUCTING||r.getFloatPolygon().npoints<3){
                say(UiText.get("É necessário um contorno fechado de área."));return;
            }
            OutlineMeasurements result=OutlineMeasurements.resolve(r,selected.axis,selected.width,active.getWidth(),active.getHeight(),1);
            if(result.geometryIssue!=null){say(outlineNotice(result));return;}
            if(selected.status.equals("ACEITO")&&EditHistory.same(r,selected.roi))return;
            history.checkpoint();
            
        }
        selected.roi=(Roi)r.clone();selected.roi.setName("cabeca_"+selected.id);selected.status="ACEITO";selected.roi.setStrokeColor(Color.green);pointerMode=false;contourEditing=false;ui.setPointerButton(false);active.setRoi((Roi)selected.roi.clone());scheduleAutosave();refresh();showLines();activateClickTool();OutlineMeasurements result=currentOutline();say(result.issue()!=null?outlineNotice(result):UiText.get("Cabeça aceita. Nova cabeça para continuar; Salvar para gravar."));
    }
    void activatePolygonTool(){IJ.setTool("polygon");}
    boolean otherReview(){
        Entry row=pendingEntry(active);
        return row!=null&&row!=selected&&resumeReview(active);
    }
    void edit(){if(otherReview())return;pointerMode=false;ui.setPointerButton(false);if(axisEditing){say(lineHint());return;}if(!selectionReady())return;clearLines(active);if(selected.status.equals("DESCARTADO"))return;history.checkpoint();capturePending();selected.status="PENDENTE";selected.method="corrigido_manualmente";selected.roi.setStrokeColor(Color.yellow);active.setRoi((Roi)selected.roi.clone());contourEditing=true;activatePolygonTool();scheduleAutosave();refresh();say(UiText.get("Amplie com +. Arraste os vértices da seleção ou redesenhe com Polygon. Depois Aceitar."));}
    void reject(){if(manualDraft!=null){cancelManualDraft();return;}if(!selectionReady()||selected.status.equals("DESCARTADO"))return;history.checkpoint();axisEditing=false;widthEditing=false;contourEditing=false;clearLines(active);selected.status="DESCARTADO";active.deleteRoi();scheduleAutosave();refresh();activateClickTool();say(UiText.get("Descartada. Clique em outra cabeça para continuar."));}
    void save() throws Exception {
        if(axisEditing){say(lineHint());return;}capturePending();ImagePlus imp=WindowManager.getCurrentImage();if(imp==null)return;List<Entry> all=objects(imp);if(all.isEmpty()){say(UiText.get("Nenhum contorno nesta imagem."));return;}
        DirectoryChooser dc=new DirectoryChooser(UiText.get("Pasta para salvar esta sessão"));String dir=dc.getDirectory();if(dir==null)return;
        String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());File folder=new File(dir,"Sapajus_"+stamp);int suffix=1;while(folder.exists())folder=new File(dir,"Sapajus_"+stamp+"_"+(suffix++));if(!folder.mkdirs())throw new IOException(UiText.get("Não foi possível criar a pasta."));
        ReportCalibration.Decision scale=calibrationFor(imp);
        BatchExporter.saveData(imp,all,folder,scale);
        say(UiText.get("Salvo em ")+folder.getAbsolutePath()+" · "+scale.detail());
    }
    ReportCalibration.Decision calibrationFor(ImagePlus image){
        Job job=jobFor(image);
        return ReportCalibration.forJob(job,image,confirmed.get(image.getID()),sharedScale,
                sameScale!=null&&sameScale.isSelected(),referenceWidth,referenceHeight,
                job==null?looseScopes.get(image.getID()):job.individualScope);
    }

    boolean calibrated(ImagePlus image){return image!=null&&calibrationFor(image).valid();}
    String overrideFor(ImagePlus image){
        Job job=image==null?null:jobFor(image);
        return job==null?loosePhases.get(image):job.phaseOverride;
    }
    MeasurementPhase proposalPhase(ImagePlus image,HeadGeometry strategy,double scale){
        MeasurementPhase phase=MeasurementPhase.resolve(projectPhase,overrideFor(image),strategy==HeadGeometry.OVAL);
        if(strategy!=HeadGeometry.OVAL||!Double.isFinite(scale)||scale<=0||MeasurementPhase.recognized(phase.id))return phase;
        int choice=chooseUnknownPhase(phase);
        if(choice==2)return speciesSettings.parameters.guidance.isEmpty()?phase.confirmed():
            new MeasurementPhase(phase.id,phase.source+"-confirmed-unclassified","none",phase.policy,false);
        if(choice==1)editProjectSpecies(image);
        phaseCancelled=true;failureContext=choice==1?null:context(image);
        detectionGuide(failureText());
        return null; // Settings may change the profile. A new click takes a fresh snapshot.
    }
    int chooseUnknownPhase(MeasurementPhase phase){
        return ProfileTheme.choose(frame,MeasurementPhase.label(phase.id),PortableProjects.t("Fase para esta proposta","Phase for this proposal"),ui,
            PortableProjects.t("Cancelar","Cancel"),PortableProjects.t("Definir fase","Set phase"),speciesSettings.parameters.guidance.isEmpty()?PortableProjects.t("Usar mínimos ordinários","Use ordinary minima"):PortableProjects.t("Continuar sem fase informada","Continue without a specified phase"));
    }
    public static ImagePlus loadJobImage(Job j){
        try{
        if(j.embeddedTiff!=null)return ProjetoSapajus.readImageBytes(j.embeddedTiff,j.path,j.width,j.height);
        if(j.embeddedProject!=null&&j.embeddedEntry!=null){
            try(ZipFile zip=new ZipFile(j.embeddedProject)){
                return ProjetoSapajus.readImageEntry(zip,j.embeddedEntry,j.width,j.height);
            }catch(Exception ex){IJ.log("Could not load embedded image "+j.path+": "+ex.getMessage());return null;}
        }
        return IJ.openImage(j.path);
        }catch(Exception ex){IJ.log("Could not load embedded image "+j.path+": "+ex.getMessage());return null;}
    }
    private Entry copyEntry(Entry source){
        Entry copy=new Entry((Roi)source.roi.clone(),source.id,source.clickX,source.clickY);
        copy.phase=source.phase;copy.status=source.status;copy.method=source.method;copy.sensitivity=source.sensitivity;copy.detectionProfileId=source.detectionProfileId;copy.detectionProfileStatus=source.detectionProfileStatus;copy.detectionProfileVersion=source.detectionProfileVersion;copy.detectionSnapshot=source.detectionSnapshot;copy.geometry=source.geometry;
        copy.width=source.width==null?null:source.width.clone();copy.axis=source.axis==null?null:source.axis.clone();return copy;
    }
    private Job copyJob(Job source){
        Job copy=new Job(source.path);copy.phaseOverride=source.phaseOverride;copy.treatmentOverride=source.treatmentOverride;copy.colorValues=source.colorValues.clone();copy.colorMode=source.colorMode;copy.image=source.image;copy.embeddedTiff=source.embeddedTiff;
        copy.embeddedProject=source.embeddedProject;copy.embeddedEntry=source.embeddedEntry;
        copy.embeddedCalibration=source.embeddedCalibration;copy.savedCalibration=source.savedCalibration==null?null:source.savedCalibration.copy();
        copy.confirmedScale=source.confirmedScale;copy.individualScope=source.individualScope;copy.width=source.width;copy.height=source.height;copy.unit=source.unit;
        copy.reviewed=source.reviewed;copy.savedEntries=new ArrayList<Entry>();
        List<Entry> current=source.image==null?null:entries.get(source.image.getID());
        List<Entry> stored=current==null?source.savedEntries:current;
        if(stored!=null)for(Entry entry:stored)copy.savedEntries.add(copyEntry(entry));
        return copy;
    }
    ProjetoSapajus.Data projectData(){
        capturePending();ProjetoSapajus.Data data=new ProjetoSapajus.Data();data.projectPhase=projectPhase;data.projectTreatment=projectTreatment;data.extensions.putAll(projectExtensions);data.species=speciesSettings.species;data.stain=speciesSettings.stain;data.profileId=speciesSettings.profileId;data.profileUse=speciesSettings.profileUse;data.profileStatus=speciesSettings.profileStatus;data.profileVersion=speciesSettings.profileVersion;data.profileSnapshot=speciesSettings.snapshot();data.speciesProfileId=speciesSettings.speciesProfileId;data.stainProfileId=speciesSettings.stainProfileId;data.taxonomySnapshot=speciesSettings.taxonomySnapshot();
        for(Job job:jobs){
            Job copy=copyJob(job);data.jobs.add(copy);
            if(copy.image!=null){
                data.entries.put(copy.image.getID(),copy.savedEntries);
                if(copy.confirmedScale!=null)data.confirmed.put(copy.image.getID(),copy.confirmedScale);
                Double scale=confirmed.get(copy.image.getID());if(scale!=null){copy.confirmedScale=scale;data.confirmed.put(copy.image.getID(),scale);}
            }
        }
        for(ImagePlus image:known.values())if(!containsImage(data.jobs,image)){
            FileInfo info=image.getOriginalFileInfo();
            String path=info!=null&&info.directory!=null?new File(info.directory,originalName(image)).getPath():originalName(image);
            Job job=new Job(path);job.phaseOverride=loosePhases.get(image);job.treatmentOverride=looseTreatments.get(image);job.individualScope=looseScopes.get(image.getID());job.image=image;job.width=image.getWidth();job.height=image.getHeight();job.savedCalibration=image.getLocalCalibration().copy();
            List<Entry> list=entries.get(image.getID());if(list!=null)for(Entry entry:list)job.savedEntries.add(copyEntry(entry));
            data.jobs.add(job);data.entries.put(image.getID(),job.savedEntries);
            Double scale=confirmed.get(image.getID());if(scale!=null){job.confirmedScale=scale;data.confirmed.put(image.getID(),scale);}
        }
        if(axisEditing&&active!=null&&selected!=null){
            double[] line=editedLine();Entry pending=copyEntry(selected);
            pending.axis=widthEditing?selected.axis:line;pending.width=widthEditing?line:selected.width;
            List<Entry> snapshot=data.entries.get(active.getID());
            if(snapshot!=null){int index=-1;for(int i=0;i<snapshot.size();i++)if(snapshot.get(i).id==selected.id){index=i;break;}if(index>=0)snapshot.set(index,pending);}
        }
        data.index=jobIndex;for(int i=0;i<data.jobs.size();i++)if(data.jobs.get(i).image==active)data.index=i;
        data.selectedId=selected==null?-1:selected.id;data.shared=sharedScale;data.same=sameScale==null||sameScale.isSelected();
        data.w=referenceWidth;data.h=referenceHeight;data.recoverySession=recoverySession;return data;
    }
    private void clearRecovery(){
        File file=recoveryFile();
        if(ProjetoSapajus.deletableRecovery(file,recoverySession))file.delete();
    }
    private File recoveryFile(){
        return new File(new File(System.getProperty("user.home"),".sperm-morphometry"),"recovery.morfstate");
    }
    private void startAutosave(){
        autosaveTimer=new javax.swing.Timer(AUTOSAVE_INTERVAL_MS,event->autosaveNow(false));autosaveTimer.start();
    }
    void scheduleAutosave(){autosaveDirty=true;autosaveRevision++;}
    private void autosaveNow(boolean force){
        if(saving||(!force&&!autosaveDirty)||jobs.isEmpty())return;
        try{
            if(!autosaveWriting.compareAndSet(false,true)){autosaveDirty=true;return;}
            final long revision=autosaveRevision;final File checkpointSource=projectFile;
            final ProjetoSapajus.Data snapshot=projectData();snapshot.stateOnly=true;snapshot.sourceProject=checkpointSource;
            for(Job job:snapshot.jobs){job.image=null;job.embeddedTiff=null;job.cached=null;job.cachedCal=null;}
            snapshot.entries.clear();
            autosaveTask=autosaveWriter.submit(()->{
                try{ProjetoSapajus.saveState(recoveryFile(),snapshot,checkpointSource);if(autosaveRevision==revision){autosaveDirty=false;debug("Recuperação automática gravada");}else autosaveDirty=true;}
                catch(Exception ex){autosaveDirty=true;long now=System.currentTimeMillis();String signature=ex.getClass().getName()+":"+String.valueOf(ex.getMessage());if(!signature.equals(lastAutosaveError)||now-lastAutosaveErrorAt>300000){IJ.log("Automatic recovery save failed; checkpoint="+recoveryFile().getName());debugError("salvamento automático em "+recoveryFile().getName(),ex);lastAutosaveError=signature;lastAutosaveErrorAt=now;}else debug("Falha repetida no salvamento automático; detalhes completos já registrados.");SwingUtilities.invokeLater(()->{if(message!=null)say(UiText.get("O salvamento automático falhou. Salve o projeto manualmente."));});}
                finally{autosaveWriting.set(false);}
            });
        }catch(Exception ex){
            autosaveWriting.set(false);autosaveDirty=true;IJ.log("Automatic recovery snapshot failed; checkpoint="+recoveryFile().getName());
            debugError("snapshot do salvamento automático",ex);if(message!=null)say(UiText.get("O salvamento automático falhou. Salve o projeto manualmente."));
        }
    }
    private void finishAutosave(){
        Future<?> task=autosaveTask;if(task==null||task.isDone())return;
        try{task.get();}catch(Exception ex){debugError("finalização do salvamento automático",ex);}
    }
    File newestValidRecovery(){
        File primary=recoveryFile();if(primary.isFile())try{ProjetoSapajus.loadState(primary);return primary;}catch(Exception ex){
            debugError("validação do checkpoint atual",ex);
            say(PortableProjects.t("Recuperação incompatível ou ilegível. Arquivo preservado.",
                "Unsupported or unreadable recovery file. File preserved."));
        }
        File backupDir=new File(primary.getAbsoluteFile().getParentFile(),"recovery_backups");File[] backups=backupDir.listFiles((dir,name)->name.startsWith("recovery_")&&name.endsWith(".morfstate"));
        if(backups==null)return null;Arrays.sort(backups,Comparator.comparingLong(File::lastModified).reversed());
        for(File backup:backups)try{ProjetoSapajus.loadState(backup);return backup;}catch(Exception ex){debugError("validação de backup de recuperação",ex);}
        return null;
    }
    private void offerRecovery(){
        File stateFile=newestValidRecovery();if(stateFile==null)return;
        int choice=JOptionPane.showConfirmDialog(frame,UiText.get("Foi encontrado um salvamento automático. Deseja recuperar a última sessão?"),
            UiText.get("Recuperar projeto"),JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE);
        if(choice!=JOptionPane.YES_OPTION)return;
        try{
            ProjetoSapajus.Data state=ProjetoSapajus.loadState(stateFile);File source=state.sourceProject;
            if(source!=null&&source.isFile())state=ProjetoSapajus.mergeState(ProjetoSapajus.load(source),state);
            resumeProject(state,source!=null&&source.isFile()?source:null);
        }catch(Exception ex){debugError("recuperação de sessão",ex);IJ.error("SpermTraceJ",UiText.get("Não foi possível recuperar a sessão: ")+ex.getMessage());}
    }
    private File backupExisting(File target)throws IOException{
        if(!target.isFile())return null;
        File folder=new File(target.getAbsoluteFile().getParentFile(),"backups");
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException(UiText.get("Não foi possível criar a pasta de backups."));
        String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS").format(new Date());
        File backup=new File(folder,target.getName()+"."+stamp+".bak");
        FileContract.copyBackup(target.toPath(),backup.toPath());
        return folder;
    }
    private void pruneProjectBackups(File folder,File target){
        if(folder!=null)ProjetoSapajus.pruneCompatibleBackups(folder,
            (dir,name)->name.startsWith(target.getName()+".")&&name.endsWith(".bak"),false);
    }
    private void saveTo(File target,boolean makeCurrent)throws Exception{
        finishAutosave();
        ProjetoSapajus.Data data=projectData();if(data.jobs.isEmpty()){say(UiText.get("Abra uma pasta ou imagem primeiro."));return;}
        try{
            ProjetoSapajus.checkTarget(target,data);
            File backups=backupExisting(target);
            say(UiText.get("Salvando projeto… aguarde."));
            if(message!=null)message.paintImmediately(0,0,message.getWidth(),message.getHeight());
            ProjetoSapajus.save(target,data);
            pruneProjectBackups(backups,target);
        }catch(Exception ex){
            say(UiText.get("Falha ao salvar o projeto: ")+String.valueOf(ex.getMessage()));
            throw ex;
        }
        completeProjectSave(target,makeCurrent);
    }
    private void completeProjectSave(File target,boolean makeCurrent){
        debug(makeCurrent?"Projeto salvo":"Cópia do projeto salva");
        if(makeCurrent){
            projectFile=target;
            for(int i=0;i<jobs.size();i++){Job job=jobs.get(i);job.embeddedProject=target;job.embeddedEntry=ProjetoSapajus.imageKey(i);job.confirmedScale=job.image==null?job.confirmedScale:confirmed.get(job.image.getID());}
            clearRecovery();autosaveDirty=false;
        }
        say(UiText.get(makeCurrent?"Projeto salvo: ":"Cópia salva: ")+target.getName());updatePosition();
    }
    private void startProjectSave(File target,boolean makeCurrent){
        if(saving){say(UiText.get("Salvamento já em andamento."));return;}
        ProjetoSapajus.Data snapshot=projectData();
        if(snapshot.jobs.isEmpty()){say(UiText.get("Abra uma pasta ou imagem primeiro."));return;}
        saving=true;setProjectInputEnabled(false);say(UiText.get("Salvando projeto… aguarde."));
        new SwingWorker<Void,Void>(){
            @Override protected Void doInBackground()throws Exception{
                Future<?> recovery=autosaveTask;if(recovery!=null)recovery.get();
                ProjetoSapajus.checkTarget(target,snapshot);
                File backups=backupExisting(target);
                ProjetoSapajus.save(target,snapshot);
                pruneProjectBackups(backups,target);
                return null;
            }
            @Override protected void done(){
                try{get();completeProjectSave(target,makeCurrent);}
                catch(Exception error){Throwable cause=error instanceof java.util.concurrent.ExecutionException&&error.getCause()!=null?error.getCause():error;debugError("salvamento do projeto",cause);say(UiText.get("Falha ao salvar o projeto: ")+String.valueOf(cause.getMessage()));IJ.error("SpermTraceJ",String.valueOf(cause.getMessage()));}
                finally{saving=false;setProjectInputEnabled(true);if(!makeCurrent&&autosaveDirty)autosaveNow(false);}
            }
        }.execute();
    }
    private void setProjectInputEnabled(boolean enabled){
        if(frame!=null){frame.setEnabled(enabled);frame.setCursor(Cursor.getPredefinedCursor(enabled?Cursor.DEFAULT_CURSOR:Cursor.WAIT_CURSOR));}
        for(Job job:jobs)if(job.image!=null&&job.image.getWindow()!=null)job.image.getWindow().setEnabled(enabled);
        if(active!=null&&active.getWindow()!=null)active.getWindow().setEnabled(enabled);
    }
    void saveProject()throws Exception{
        if(projectFile==null){saveProjectAs();return;}
        saveTo(projectFile,true);
    }
    void saveProjectAsync(){
        if(projectFile==null){saveProjectAsAsync();return;}
        startProjectSave(projectFile,true);
    }
    void saveProjectAsAsync(){
        String base=projectFile==null?"Sperm_Morphometry":projectFile.getName().replaceFirst("(?i)[.]morfproj(?:[.]zip)?$","");
        SaveDialog dialog=new SaveDialog(UiText.get("Salvar projeto como"),base,".morfproj");
        if(dialog.getFileName()!=null)startProjectSave(new File(dialog.getDirectory(),dialog.getFileName()),true);
    }
    void saveProjectCopyAsync(){
        String base=projectFile==null?"Sperm_Morphometry_copia":projectFile.getName().replaceFirst("(?i)[.]morfproj(?:[.]zip)?$","")+"_copia";
        SaveDialog dialog=new SaveDialog(UiText.get("Salvar cópia do projeto"),base,".morfproj");
        if(dialog.getFileName()!=null)startProjectSave(new File(dialog.getDirectory(),dialog.getFileName()),false);
    }
    void saveProjectAs()throws Exception{
        String base=projectFile==null?"Sperm_Morphometry":projectFile.getName().replaceFirst("(?i)[.]morfproj(?:[.]zip)?$","");
        SaveDialog dialog=new SaveDialog(UiText.get("Salvar projeto como"),base,".morfproj");
        if(dialog.getFileName()==null)return;
        File target=new File(dialog.getDirectory(),dialog.getFileName());saveTo(target,true);
    }
    void saveProjectCopy()throws Exception{
        String base=projectFile==null?"Sperm_Morphometry_copia":projectFile.getName().replaceFirst("(?i)[.]morfproj(?:[.]zip)?$","")+"_copia";
        SaveDialog dialog=new SaveDialog(UiText.get("Salvar cópia do projeto"),base,".morfproj");
        if(dialog.getFileName()==null)return;
        saveTo(new File(dialog.getDirectory(),dialog.getFileName()),false);
    }
    void openProject()throws Exception{
        if(manualDrawBlocked())return;
        finishAutosave();
        JFileChooser dialog=new JFileChooser();dialog.setDialogTitle(UiText.get("Abrir projeto de medidas"));
        dialog.setFileFilter(PortableProjects.FILTER);
        if(dialog.showOpenDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        File file=dialog.getSelectedFile();
        if(!jobs.isEmpty()||!known.isEmpty()){
            String[] options={UiText.get("Salvar antes"),UiText.get("Abrir sem salvar"),UiText.get("Cancelar")};
            int choice=JOptionPane.showOptionDialog(frame,UiText.get("Existe uma sessão aberta. Como deseja continuar?"),UiText.get("Abrir projeto"),JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,options,options[0]);
            if(choice<0||choice==2)return;if(choice==0)saveProject();
        }
        ProjetoSapajus.Data data=ProjetoSapajus.load(file);debug("Projeto aberto");File saved=newestValidRecovery();
        if(saved!=null){
            try{
                ProjetoSapajus.Data state=ProjetoSapajus.loadState(saved);
                if(state.sourceProject!=null&&state.sourceProject.getCanonicalFile().equals(file.getCanonicalFile())){
                    int recover=JOptionPane.showConfirmDialog(frame,UiText.get("Há alterações automáticas mais recentes para este projeto. Recuperá-las?"),
                        UiText.get("Recuperar projeto"),JOptionPane.YES_NO_OPTION,JOptionPane.QUESTION_MESSAGE);
                    if(recover==JOptionPane.YES_OPTION)data=ProjetoSapajus.mergeState(data,state);
                }
            }catch(Exception ex){debugError("recuperação ao abrir projeto",ex);}
        }
        resumeProject(data,file);
    }
    void resumeProject(ProjetoSapajus.Data data,File file){
        if(manualDrawBlocked())return;
        clearManualDraft();
        finishAutosave();
        history.histories.clear();history.redos.clear();
        if(active!=null&&containsImage(jobs,active))workspace.closePhotoWindow(active);
        projectPhase=data.projectPhase;projectTreatment=data.projectTreatment;projectExtensions=(Properties)data.extensions.clone();loosePhases.clear();looseTreatments.clear();jobs=data.jobs;entries.clear();confirmed.clear();looseScopes.clear();known.clear();
        for(Job job:jobs){job.image=null;job.cached=null;if(job.savedEntries==null)job.savedEntries=new ArrayList<Entry>();}
        sharedScale=data.shared;referenceWidth=data.w;referenceHeight=data.h;
        recoverySession=data.recoverySession==null?UUID.randomUUID().toString():data.recoverySession;
        sameScale.setSelected(data.same);speciesSettings.restore(data);speciesSettings.restoreTaxonomySnapshot(data.taxonomySnapshot);active=null;selected=null;axisEditing=false;cancelCalibration(false);
        projectFile=file;jobIndex=-1;switchJob(data.index);
        if(active!=null){for(Entry e:objects(active))if(e.id==data.selectedId)selected=e;if(selected!=null){active.setRoi((Roi)selected.roi.clone());refresh();showLines();}}
        activateClickTool();say(speciesSettings.automaticProfileBlockReason()!=null?speciesSettings.automaticProfileBlockReason():UiText.get("Projeto retomado com medições, contornos e pixel size preservados."));updatePosition();autosaveDirty=true;autosaveNow(true);
    }
    private static String html(String value){return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    String positionText(){
        String image="",text="";
        if(jobIndex>=0&&jobIndex<jobs.size()){
            Job job=jobs.get(jobIndex);image=job.path==null?"":new File(job.path).getName();if(image.isEmpty()&&active!=null)image=originalName(active);
            text=UiText.get("Imagem ")+(jobIndex+1)+" / "+jobs.size()+" — "+image;
        }else if(active!=null){image=originalName(active);text=UiText.get("Imagem ")+"1 / 1 — "+image;}
        if(!text.isEmpty()||projectFile!=null)text+=(text.isEmpty()?"":" | ")+(UiText.english?"Species: ":"Espécie: ")+speciesSettings.species;
        return text;
    }
    String projectStem(){
        if(projectFile==null)return "";
        String name=projectFile.getName();int suffix=name.toLowerCase(Locale.ROOT).lastIndexOf(".morfproj.");if(suffix>0&&name.toLowerCase(Locale.ROOT).endsWith(".bak"))name=name.substring(0,suffix);else if(name.toLowerCase(Locale.ROOT).endsWith(".bak"))return "";return name.replaceFirst("(?i)[.]morfproj(?:[.]zip)?$","");
    }
    String excelName(){
        String stem=projectStem().trim();
        for(char c:new char[]{'/',(char)92,'<','>',':','"', '|','?','*'})stem=stem.replace(c,'_');
        stem=stem.replaceAll("[\\p{Cntrl}]","_");
        return "medidas_"+(stem.isEmpty()?"projeto_nao_nomeado":stem)+".xlsx";
    }
    void rememberColor(ImagePlus image,String mode){
        Job job=jobFor(image);if(job==null)return;
        job.colorValues=new int[]{preview.amount(image,0),preview.amount(image,1),preview.amount(image,2)};job.colorMode=mode;scheduleAutosave();
    }
    private static String fitHeader(String value,int width,FontMetrics metrics){
        if(metrics.stringWidth(value)<=width)return value;
        int[] letters=value.codePoints().toArray();
        // Keep the image counter at the start and the identifying suffix at the end.
        int low=0,high=letters.length;
        while(low<high){
            int count=(low+high+1)/2,tail=count/3;
            String test=new String(letters,0,count-tail)+"…"+new String(letters,letters.length-tail,tail);
            if(metrics.stringWidth(test)<=width)low=count;else high=count-1;
        }
        int tail=low/3;
        return new String(letters,0,low-tail)+"…"+new String(letters,letters.length-tail,tail);
    }
    void updatePosition(){
        if(position==null)return;String text=positionText();
        int width=Math.max(1,position.getWidth()>0?position.getWidth():360);
        String species=(UiText.english?"Species: ":"Espécie: ")+speciesSettings.species;
        String suffix=" | "+species;
        String image=text.endsWith(suffix)?text.substring(0,text.length()-suffix.length()):"";
        String stem=projectStem();
        String project=(UiText.english?"Project: ":"Projeto: ")+(stem.isEmpty()?(UiText.english?"Unnamed project":"Projeto não nomeado"):stem);
        String details=text.isEmpty()?project:species+"   ·   "+project;
        FontMetrics metrics=position.getFontMetrics(position.getFont());
        StringBuilder display=new StringBuilder("<html>");
        if(!image.isEmpty()){
            display.append("<b>").append(html(fitHeader(image,width,position.getFontMetrics(position.getFont().deriveFont(Font.BOLD))))).append("</b><br>");
        }
        if(!text.isEmpty()&&metrics.stringWidth(details)>width){
            display.append(html(fitHeader(species,width,metrics))).append("<br>").append(html(fitHeader(project,width,metrics)));
        }else display.append(html(fitHeader(details,width,metrics)));
        String markup=display.append("</html>").toString();
        if(!markup.equals(position.getText()))position.setText(markup);
        javax.swing.text.View view=(javax.swing.text.View)position.getClientProperty("html");
        if(view!=null)view.setSize(width,0);
        int height=(int)Math.ceil(view.getPreferredSpan(javax.swing.text.View.Y_AXIS))+2;
        position.setPreferredSize(new Dimension(1,height));position.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
        position.setToolTipText("<html>"+html(text)+"<br>"+html(project)+"</html>");position.getAccessibleContext().setAccessibleName(text+" "+project);

        for(Container parent=position.getParent();parent!=null;parent=parent.getParent()){parent.invalidate();if(parent instanceof JComponent)((JComponent)parent).revalidate();}
        position.repaint();
    }

    public static class Job{ String phaseOverride,treatmentOverride;public String colorMode="original";public int[] colorValues=new int[3];public String path;public ImagePlus image;public byte[] embeddedTiff;public File embeddedProject;public String embeddedEntry;public ImageProcessor cached;public Calibration cachedCal;public Calibration savedCalibration;ReportCalibration.Evidence embeddedCalibration;ReportCalibration.ImageScope individualScope;public Double confirmedScale;public int width,height;public String unit="pixel";public double calibrationInput=Double.NaN,calibrationUm=Double.NaN,calibrationPixels=Double.NaN;public String calibrationUnit="",calibrationImageName="";public List<Entry> savedEntries=new ArrayList<Entry>();public boolean reviewed=false;public Job(String p){path=p;}}
    public static int compareNaturalNames(String left,String right){
        int i=0,j=0;
        while(i<left.length()&&j<right.length()){
            char a=left.charAt(i),b=right.charAt(j);
            if(Character.isDigit(a)&&Character.isDigit(b)){
                int startA=i,startB=j;while(i<left.length()&&Character.isDigit(left.charAt(i)))i++;while(j<right.length()&&Character.isDigit(right.charAt(j)))j++;
                int significantA=startA;while(significantA<i&&left.charAt(significantA)=='0')significantA++;
                int significantB=startB;while(significantB<j&&right.charAt(significantB)=='0')significantB++;
                int lengthA=i-significantA,lengthB=j-significantB;
                if(lengthA!=lengthB)return lengthA<lengthB?-1:1;
                for(int k=0;k<lengthA;k++){char ca=left.charAt(significantA+k),cb=right.charAt(significantB+k);if(ca!=cb)return ca<cb?-1:1;}
                int zerosA=significantA-startA,zerosB=significantB-startB;if(zerosA!=zerosB)return zerosA<zerosB?-1:1;
            }else{
                int ca=Character.toLowerCase(a),cb=Character.toLowerCase(b);if(ca!=cb)return ca<cb?-1:1;i++;j++;
            }
        }
        return Integer.compare(left.length()-i,right.length()-j);
    }
    public static List<Job> discover(File folder){File[] fs=folder.listFiles();List<Job> out=new ArrayList<Job>();if(fs==null)return out;Arrays.sort(fs,(a,b)->compareNaturalNames(a.getName(),b.getName()));for(File f:fs){String n=f.getName().toLowerCase(Locale.ROOT);if(f.isFile()&&(n.endsWith(".jpg")||n.endsWith(".jpeg")||n.endsWith(".png")||n.endsWith(".tif")||n.endsWith(".tiff")))out.add(new Job(f.getAbsolutePath()));}return out;}
    public static void setScale(ImagePlus im,double scale){if(!(scale>0)||Double.isInfinite(scale))throw new IllegalArgumentException(UiText.get("Escala inválida"));Calibration c=im.getLocalCalibration().copy();c.pixelWidth=scale;c.pixelHeight=scale;c.setUnit("µm");c.setYUnit("µm");im.setIgnoreGlobalCalibration(true);im.setCalibration(c);}
    public static boolean sameDimensions(ImagePlus im,int w,int h){return im.getWidth()==w&&im.getHeight()==h;}
    boolean pending(){return (manualDraft!=null&&manualDraft.hasPoints())||axisEditing||pendingEntry(active)!=null;}
    static List<Job> selectedImages(File[] files,List<Job> existing)throws IOException{
        Set<File> seen=new HashSet<File>();
        for(Job job:existing)seen.add(new File(job.path).getCanonicalFile());
        List<Job> accepted=new ArrayList<Job>();
        for(File selected:files){
            File file=selected.getCanonicalFile();
            if(!file.isFile()||!file.getName().matches("(?i).+[.](jpe?g|png|tiff?)")||!seen.add(file))continue;
            Job job=new Job(file.getPath());
            ImagePlus image=loadJobImage(job);
            if(image==null)continue;
            try{
                if(image.getBitDepth()!=24||image.getStackSize()!=1)continue;
                image.setIgnoreGlobalCalibration(true);
                job.savedCalibration=image.getLocalCalibration().copy();
                job.width=image.getWidth();job.height=image.getHeight();
                // Physical measurements require confirmation through the usual calibration control.
                accepted.add(job);
            }finally{image.flush();}
        }
        return accepted;
    }
    static Double embeddedMicrometres(Job job){
        ReportCalibration.Evidence e=ReportCalibration.Evidence.of(job.savedCalibration);
        return e!=null&&e.agrees(e.x)?e.x:null;
    }
    private boolean reviewImportedScales(List<Job> added,boolean append){
        JTextArea details=new JTextArea(8,38);details.setEditable(false);
        boolean hasScales=false;
        for(Job job:added){
            Double scale=embeddedMicrometres(job);
            if(scale!=null){details.append(new File(job.path).getName()+" · "+scale+" µm/px\n");hasScales=true;}
        }
        boolean shared=append&&sameScale.isSelected()&&sharedScale!=null;
        if(!hasScales&&!shared)return true;
        JPanel content=new JPanel(new BorderLayout(4,4));
        if(shared){
            JTextArea affected=new JTextArea(batchScopePreview(false,sharedScale,referenceWidth,referenceHeight),8,48);
            affected.setEditable(false);affected.setCaretPosition(0);
            JPanel preview=new JPanel(new BorderLayout());
            preview.add(new JLabel(ui.t("A importação desativa a escala compartilhada do lote.","Importing turns off the shared batch scale.")),BorderLayout.NORTH);
            preview.add(new JScrollPane(affected));content.add(preview,BorderLayout.NORTH);
        }
        JCheckBox use=new JCheckBox(ui.t("Confirmo as escalas individuais listadas","I confirm the listed individual scales"));
        if(hasScales){details.setCaretPosition(0);content.add(new JScrollPane(details),BorderLayout.CENTER);content.add(use,BorderLayout.SOUTH);}
        if(JOptionPane.showConfirmDialog(frame,content,ui.t("Calibração das imagens","Image calibration"),JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return false;
        if(use.isSelected())for(Job job:added){
            job.confirmedScale=embeddedMicrometres(job);
            if(job.confirmedScale!=null)job.savedCalibration.setUnit("µm");
        }
        return true;
    }
    void openSelectedImages()throws Exception{
        if(pending()){say(ui.t("Conclua a revisão pendente antes de abrir imagens.","Finish the pending review before opening images."));return;}
        JFileChooser chooser=new JFileChooser();
        chooser.setDialogTitle(ui.t("Abrir imagem","Open image"));
        chooser.setMultiSelectionEnabled(true);chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("RGB · JPEG / PNG / TIFF","jpg","jpeg","png","tif","tiff"));
        if(chooser.showOpenDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        File[] files=chooser.getSelectedFiles();
        if(files.length==0 && chooser.getSelectedFile()!=null)files=new File[]{chooser.getSelectedFile()};
        boolean replace=false;
        if(projectFile!=null||!jobs.isEmpty()||!known.isEmpty()){
            String[] options={ui.t("Adicionar ao atual","Add to current"),ui.t("Iniciar outro projeto","Start another project"),ui.t("Cancelar","Cancel")};
            int choice=JOptionPane.showOptionDialog(frame,ui.t("Destino das imagens selecionadas","Destination for selected images"),chooser.getDialogTitle(),JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,options,options[2]);
            if(choice<0||choice==2)return;
            replace=choice==1;
        }
        List<Job> existing=replace?new ArrayList<Job>():new ArrayList<Job>(jobs);
        if(!replace)for(ImagePlus image:known.values()){
            FileInfo info=image.getOriginalFileInfo();
            if(info!=null && info.directory!=null && info.fileName!=null)existing.add(new Job(new File(info.directory,info.fileName).getPath()));
        }
        List<Job> added=selectedImages(files,existing);
        if(!added.isEmpty()){
            if(!reviewImportedScales(added,!replace))return;
            if(replace && !createNewProject())return;
            int first=jobs.size();jobs.addAll(added);
            sameScale.setSelected(false);sharedScale=null;
            scheduleAutosave();switchJob(first);
        }
        String summary=ui.t("Selecionadas: ","Selected: ")+files.length+ui.t(" · Importadas: "," · Imported: ")+added.size();
        if(added.size()<files.length)summary+=ui.t(" · Verifique duplicatas, formato RGB e leitura do arquivo."," · Check duplicates, RGB format and file readability.");
        if(!added.isEmpty())summary+=ui.t(" · Confira a calibração individual."," · Review individual calibration.");
        say(summary);
    }
    void openFolder(){if(pending()){say(UiText.get("Aceite ou descarte propostas pendentes antes de abrir a pasta."));return;}DirectoryChooser dc=new DirectoryChooser(UiText.get("Pasta com as imagens do lote"));String dir=dc.getDirectory();if(dir==null)return;List<Job> found=discover(new File(dir));if(found.isEmpty()){say(UiText.get("Nenhuma imagem JPG/PNG/TIF nesta pasta."));return;}GenericDialog gd=new GenericDialog(UiText.get("Imagens da pasta"));gd.addMessage(ReportAppearance.count(found.size(), "imagem encontrada.", "imagens encontradas.", "image found.", "images found."));gd.addNumericField(UiText.get("Quantidade a carregar"),Math.min(20,found.size()),0);gd.showDialog();if(gd.wasCanceled())return;double requested=gd.getNextNumber();if(Double.isNaN(requested)||requested<1||requested>found.size()||requested!=Math.floor(requested)){say(UiText.get("Informe uma quantidade inteira entre 1 e ")+found.size()+".");return;}found=new ArrayList<Job>(found.subList(0,(int)requested));int first=jobs.size();for(Job j:found){boolean exists=false;for(Job old:jobs)if(old.path.equals(j.path))exists=true;if(!exists)jobs.add(j);}if(jobs.size()==first){say(UiText.get("As imagens dessa pasta já estão na fila."));return;}scheduleAutosave();switchJob(first);}
    static void restoreJob(Job j){if(j.image!=null&&j.image.getProcessor()==null&&j.cached!=null){j.image.setProcessor(j.cached.duplicate());if(j.cachedCal!=null)j.image.setCalibration(j.cachedCal.copy());}}
    Job jobFor(ImagePlus image){
        for(Job job:jobs)if(job.image==image)return job;return null;
    }
    void switchJob(int index){
        if(index<0||index>=jobs.size())return;
        if(resumeReview(active))return;
        clearManualDraft();
        batchFinished=false;
        capturePending();Job next=jobs.get(index);ImagePlus previous=active;
        PhotoWorkspace.Placement placement=previous!=null && containsImage(jobs,previous) ? workspace.placement(previous) : null;
        if(previous!=null&&previous!=next.image&&containsImage(jobs,previous)){
            Job old=jobFor(previous);
            if(old!=null){
                List<Entry> oldEntries=entries.remove(previous.getID());if(oldEntries!=null)old.savedEntries=oldEntries;
                old.savedCalibration=previous.getLocalCalibration().copy();old.confirmedScale=confirmed.remove(previous.getID());
                preview.leave(previous);workspace.closePhotoWindow(previous);old.image=null;old.cached=null;known.remove(previous.getID());
            }
        }
        if(next.image==null)next.image=loadJobImage(next);
        ImagePlus image=next.image;
        if(image==null){active=null;jobIndex=index;updatePosition();say(UiText.get("Não foi possível abrir ")+new File(next.path).getName()+UiText.get(". Use Próxima imagem para seguir."));return;}
        if(image.getBitDepth()!=24||image.getStackSize()!=1){active=image;jobIndex=index;restoreImageIdentity(image,next.path);updatePosition();say(UiText.get("Imagem não RGB ou pilha: não será analisada. Use Próxima imagem."));return;}
        if(next.embeddedCalibration==null)next.embeddedCalibration=ReportCalibration.Evidence.of(image.getLocalCalibration());
        if(next.savedCalibration!=null){image.setIgnoreGlobalCalibration(true);image.setCalibration(next.savedCalibration.copy());}
        restoreImageIdentity(image,next.path);
        next.width=image.getWidth();next.height=image.getHeight();next.savedCalibration=image.getLocalCalibration().copy();
        active=image;known.put(image.getID(),image);entries.put(image.getID(),next.savedEntries);
        selected=null;axisEditing=false;cancelCalibration(false);jobIndex=index;updatePosition();
        restoreScale(next,image);
        preview.apply(image,next.colorValues);if(ui!=null)ui.updateColorValues(image);
        image.show();if(image.getWindow()!=null){WindowManager.setCurrentWindow(image.getWindow());image.getWindow().toFront();}
        refresh();activateClickTool();workspace.showJob(placement);
        say(UiText.get("Imagem ")+(index+1)+UiText.get(" de ")+jobs.size()+": "+originalName(image)+" · "+calibrationFor(image).detail());
    }
    void restoreScale(Job next,ImagePlus image){
        confirmed.remove(image.getID());
        if(next.confirmedScale!=null)confirmed.put(image.getID(),next.confirmedScale);
    }
    void nextImage(){
        if(manualDrawBlocked())return;
        if(pending()){say(UiText.get("Aceite ou descarte as propostas antes de concluir esta imagem."));return;}
        if(jobIndex>=0&&jobIndex<jobs.size())jobs.get(jobIndex).reviewed=true;
        autosaveDirty=true;autosaveNow(true);
        if(jobIndex+1<jobs.size())switchJob(jobIndex+1);else say(UiText.get("Fim da fila. Clique Salvar Excel do lote para exportar."));
    }
    void sameScaleChanged(){
        boolean enabled=sameScale.isSelected();
        sameScale.setSelected(!enabled); // preview without committing the toggle
        Double scale=sharedScale;
        int width=referenceWidth,height=referenceHeight;
        if(enabled&&scale==null&&active!=null){
            ReportCalibration.Decision current=calibrationFor(active);
            if(current.valid()){
                scale=current.scale;width=active.getWidth();height=active.getHeight();
            }
        }
        if(!confirmBatchScope(enabled,scale,width,height))return;
        sameScale.setSelected(enabled);sharedScale=scale;referenceWidth=width;referenceHeight=height;
        scheduleAutosave();updatePosition();
    }
    boolean containsImage(List<Job> list,ImagePlus im){for(Job j:list)if(j.image==im)return true;return false;}
    void saveBatch()throws Exception{if(axisEditing){say(lineHint());return;}capturePending();List<Job> all=new ArrayList<Job>(jobs);for(ImagePlus im:known.values())if(!containsImage(all,im)){Job j=new Job(originalName(im));j.image=im;j.individualScope=looseScopes.get(im.getID());all.add(j);}if(all.isEmpty()){say(UiText.get("Abra uma pasta ou proponha uma cabeça primeiro."));return;}JFileChooser chooser=new JFileChooser(projectFile==null?null:projectFile.getAbsoluteFile().getParentFile());
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(),excelName()));
        if(chooser.showSaveDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        File excel=chooser.getSelectedFile();if(!excel.getName().toLowerCase(Locale.ROOT).endsWith(".xlsx"))excel=new File(excel.getParentFile(),excel.getName()+".xlsx");
        boolean replace=excel.exists();if(replace&&JOptionPane.showConfirmDialog(frame,ui.t("Substituir a planilha existente?","Replace existing workbook?"),excel.getName(),JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        File dir=excel.getAbsoluteFile().getParentFile();String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());File folder=new File(dir,"SpermTraceJ_Lote_"+stamp);int suffix=1;while(folder.exists())folder=new File(dir,"SpermTraceJ_Lote_"+stamp+"_"+(suffix++));if(!folder.mkdirs())throw new IOException(UiText.get("Falha ao criar pasta"));exportBatch(all,entries,confirmed,folder,sharedScale,sameScale!=null&&sameScale.isSelected(),referenceWidth,referenceHeight,speciesSettings);File staged=new File(folder,UiText.english?"batch_measurements.xlsx":"medidas_lote.xlsx");
        ExportTransaction.workbook(excel,replace,temp->java.nio.file.Files.copy(staged.toPath(),temp.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING));
        say(excel.getAbsolutePath()+" · ROIs: "+folder.getName());}
    public static void exportBatch(List<Job> jobs,Map<Integer,List<Entry>> entries,Map<Integer,Double> confirmed,File folder)throws Exception{
        BatchExporter.exportBatch(jobs,entries,confirmed,folder,null,false,0,0);
    }
    public static void exportBatch(List<Job> jobs,Map<Integer,List<Entry>> entries,Map<Integer,Double> confirmed,File folder,Double batchScale,boolean useBatchScale,int batchWidth,int batchHeight)throws Exception{
        BatchExporter.exportBatch(jobs,entries,confirmed,folder,batchScale,useBatchScale,batchWidth,batchHeight);
    }
    public static void exportBatch(List<Job> jobs,Map<Integer,List<Entry>> entries,Map<Integer,Double> confirmed,File folder,Double batchScale,boolean useBatchScale,int batchWidth,int batchHeight,SpeciesSettings settings)throws Exception{
        BatchExporter.exportBatch(jobs,entries,confirmed,folder,batchScale,useBatchScale,batchWidth,batchHeight,settings);
    }

    public static void saveData(ImagePlus imp,List<Entry> all,File folder,boolean useCalibration) throws Exception {
        BatchExporter.saveData(imp,all,folder,useCalibration,null);
    }
    public static void saveData(ImagePlus imp,List<Entry> all,File folder,boolean useCalibration,Calibration calibrationOverride) throws Exception {
        BatchExporter.saveData(imp,all,folder,useCalibration,calibrationOverride);
    }
        // Linhas sobre o contorno: comprimento proposto pela maior distância entre pontas;
    // largura é a maior corda INTERNA perpendicular à direção do comprimento.
    public static double[] dimensions(Roi roi,double[] manual){
        return new HeadChords(roi).measure(manual,null);
    }
    // ImageJ Line uses pixel centers; area ROI vertex coordinates use pixel corners.
    static Line borderLine(double[] d,int i){return new Line(d[i]-.5,d[i+1]-.5,d[i+2]-.5,d[i+3]-.5);}
    static boolean inside(ij.process.FloatPolygon p,double x,double y){boolean in=false;for(int i=0,j=p.npoints-1;i<p.npoints;j=i++){
        double ax=p.xpoints[j],ay=p.ypoints[j],bx=p.xpoints[i],by=p.ypoints[i],dx=bx-ax,dy=by-ay,t=((x-ax)*dx+(y-ay)*dy)/Math.max(dx*dx+dy*dy,1e-20);t=Math.max(0,Math.min(1,t));if(Math.hypot(x-ax-t*dx,y-ay-t*dy)<1e-6)return true;
        if((ay>y)!=(by>y)&&x<(bx-ax)*(y-ay)/(by-ay)+ax)in=!in;
    }return in;}
    void clearLines(ImagePlus im){if(im==null)return;Overlay ov=im.getOverlay();if(ov==null)return;for(int i=ov.size()-1;i>=0;i--){String name=ov.get(i).getName();if(name!=null&&name.startsWith("Sapajus_Dimensao_"))ov.remove(i);}im.setOverlay(ov);}
    private OutlineMeasurements currentOutline(){
        return OutlineMeasurements.resolve(selected.roi,selected.axis,selected.width,
                active.getWidth(),active.getHeight(),1);
    }
    private String outlineNotice(OutlineMeasurements result){
        return originalName(active)+" · "+PortableProjects.t("ID ","ID ")+selected.id+" · "+result.issue();
    }
    void showLines(){
        if(active==null||selected==null||selected.status.equals("DESCARTADO"))return;
        OutlineMeasurements result=currentOutline();
        clearLines(active);
        Overlay overlay=active.getOverlay();if(overlay==null)overlay=new Overlay();
        for(int i=0;i<2;i++){
            if(!Double.isFinite(result.lines[8+i]))continue;
            Line line=borderLine(result.lines,4*i);
            line.setStrokeColor(i==0?Color.cyan:Color.magenta);
            line.setName(i==0?"Sapajus_Dimensao_Comprimento":"Sapajus_Dimensao_Largura");
            overlay.add(line);
        }
        active.setOverlay(overlay);
        if(result.issue()!=null)say(outlineNotice(result));
    }
    void viewLines(){
        if(!selectionReady())return;
        if(axisEditing){say(lineHint());return;}
        capturePending();showLines();
        if(currentOutline().issue()==null)say(ui.t("Ciano: comprimento. Magenta: largura perpendicular.",
                "Cyan: length. Magenta: perpendicular width."));
    }
    static String dimensionMethod(Entry e){
        return e.axis==null?"maior_corda_interna_e_largura_maxima_perpendicular":"maior_corda_na_direcao_manual_e_largura_maxima_perpendicular";
    }
    static double[] measures(Entry e){
        return new HeadChords(e.roi).measure(e.axis,e.width);
    }
    double[] editedLine(){
        Roi r=active.getRoi();
        if(!(r instanceof Line))throw new IllegalArgumentException(ui.t("Selecione uma linha reta.","Select a straight line."));
        Line l=(Line)r;
        double[] line={l.x1d+.5,l.y1d+.5,l.x2d+.5,l.y2d+.5};
        if(!widthEditing){
            OutlineMeasurements result=OutlineMeasurements.resolve(selected.roi,line,null,active.getWidth(),active.getHeight(),1);
            if(result.issue()!=null)throw new IllegalArgumentException(outlineNotice(result));
            return line;
        }
        // Keep the measured width perpendicular to the longitudinal axis.
        OutlineMeasurements basis=OutlineMeasurements.resolve(selected.roi,selected.axis,null,active.getWidth(),active.getHeight(),1);
        if(basis.issue()!=null)throw new IllegalArgumentException(outlineNotice(basis));
        double[] d=basis.lines;
        double nx=(d[1]-d[3])/d[8],ny=(d[2]-d[0])/d[8];
        double half=((l.x2d-l.x1d)*nx+(l.y2d-l.y1d)*ny)/2;
        if(Math.abs(half)<1e-8)throw new IllegalArgumentException(ui.t("A largura deve ser positiva.","Width must be positive."));
        double cx=(line[0]+line[2])/2,cy=(line[1]+line[3])/2;
        return new double[]{cx-half*nx,cy-half*ny,cx+half*nx,cy+half*ny};
    }
    void adjustAxis(){startLine(false);}
    void startLine(boolean transverse){
        if(otherReview())return;
        if(!selectionReady()||selected.status.equals("DESCARTADO"))return;
        if(axisEditing){say(lineHint());return;}pointerMode=false;ui.setPointerButton(false);
        capturePending();
        OutlineMeasurements result=currentOutline();
        if(result.geometryIssue!=null){say(outlineNotice(result));return;}
        int i=transverse?4:0;
        double[] d=result.lines;
        if(!Double.isFinite(d[8+i/4])){
            // Initialize an editing handle only. The user must accept the edit.
            OutlineMeasurements handle=OutlineMeasurements.resolve(selected.roi,transverse?selected.axis:null,
                    null,active.getWidth(),active.getHeight(),1);
            d=handle.lines;
            if(!Double.isFinite(d[8+i/4])){say(outlineNotice(result));return;}
        }
        history.checkpoint();
        selected.status="PENDENTE";axisEditing=true;widthEditing=transverse;contourEditing=false;
        active.setRoi(borderLine(d,i));
        IJ.setTool("line");scheduleAutosave();refresh();say(lineHint());
    }
    String lineHint(){
        return widthEditing?ui.t("A largura usa a maior corda perpendicular. Em caso de empate, posicione a linha preferida.","Width uses the longest perpendicular chord. Position the line to choose between ties."):
            ui.t("Ajuste o comprimento e clique em Aceitar edição.","Adjust the length and click Accept edit.");
    }

    static void restoreImageIdentity(ImagePlus image,String sourcePath){
        if(image==null||sourcePath==null||sourcePath.trim().isEmpty())return;
        File source=new File(sourcePath);String original=source.getName();if(original.isEmpty())return;
        FileInfo info=image.getOriginalFileInfo();if(info==null)info=new FileInfo();
        File parent=source.getAbsoluteFile().getParentFile();info.fileName=original;info.directory=parent==null?"":parent.getAbsolutePath()+File.separator;
        image.setFileInfo(info);image.setTitle(original);
    }
    public static String originalName(ImagePlus imp){FileInfo info=imp.getOriginalFileInfo();return info!=null&&info.fileName!=null&&!info.fileName.isEmpty()?info.fileName:imp.getTitle();}
    public static String pixelHash(ImagePlus im)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");int[] pix=(int[])im.getProcessor().getPixels();for(int p:pix){d.update((byte)(p>>16));d.update((byte)(p>>8));d.update((byte)p);}StringBuilder b=new StringBuilder();for(byte v:d.digest())b.append(String.format("%02x",v&255));return b.toString();}

    public static double polygonArea(Roi r){ij.process.FloatPolygon p=r.getFloatPolygon();double a=0;for(int i=0;i<p.npoints;i++){int j=(i+1)%p.npoints;a+=(double)p.xpoints[i]*p.ypoints[j]-(double)p.xpoints[j]*p.ypoints[i];}return Math.abs(a)/2;}
    public static double clickSensitivity(ImagePlus im,double x,double y,Roi base){return clickSensitivity(im,x,y,base,Double.NaN);}
    static double clickSensitivity(ImagePlus im,double x,double y,Roi base,double pixelSize){return clickSensitivity(im,x,y,base,pixelSize,false);}
    static double clickSensitivity(ImagePlus im,double x,double y,Roi base,double pixelSize,boolean postCooling){return clickSensitivity(im,x,y,base,pixelSize,postCooling,DetectionProfiles.localReference());}
    static double clickSensitivity(ImagePlus im,double x,double y,Roi base,double pixelSize,boolean postCooling,DetectionProfiles.Parameters params){double a=polygonArea(base),lo=a,hi=a,shift=pxParam(params,"sensitivity.shift.px",pixelSize);double[][] shifts={{-shift,0},{shift,0},{0,-shift},{0,shift}};for(double[] d:shifts){try{double b=polygonArea(propose(im,x+d[0],y+d[1],pixelSize,postCooling,params));lo=Math.min(lo,b);hi=Math.max(hi,b);}catch(Exception ex){return Double.POSITIVE_INFINITY;}}return (hi-lo)/Math.max(a,1);}
    // Segmentação local; the profile stores detector inputs while this legacy implementation remains the reference.
    static double labf(double t){return t>.008856?Math.cbrt(t):7.787*t+16.0/116;}
    static double linear(int v){double a=v/255.0;return a<=.04045?a/12.92:Math.pow((a+.055)/1.055,2.4);}
    static double median(List<Double> vals){Collections.sort(vals);int n=vals.size();return n%2==1?vals.get(n/2):(vals.get(n/2-1)+vals.get(n/2))/2;}
    static int angleSector(double x,double y,double cx,double cy,int count){double theta=Math.atan2(y-cy,x-cx);if(theta<0)theta+=2*Math.PI;return Math.min(count-1,(int)(theta*count/(2*Math.PI)));}
    static boolean[] morph(boolean[] src,int w,int h,int radius,boolean dilate){boolean[] dst=new boolean[src.length];for(int y=0;y<h;y++)for(int x=0;x<w;x++){boolean v=!dilate;outer:for(int dy=-radius;dy<=radius;dy++)for(int dx=-radius;dx<=radius;dx++){if(dx*dx+dy*dy>radius*radius)continue;int xx=x+dx,yy=y+dy;boolean z=xx>=0&&yy>=0&&xx<w&&yy<h&&src[yy*w+xx];if(dilate&&z){v=true;break outer;}if(!dilate&&!z){v=false;break outer;}}dst[y*w+x]=v;}return dst;}
    static double sample(float[] p,int w,int h,double x,double y){x=Math.max(0,Math.min(w-1,x));y=Math.max(0,Math.min(h-1,y));int xx=(int)x,yy=(int)y;double fx=x-xx,fy=y-yy;int x2=Math.min(xx+1,w-1),y2=Math.min(yy+1,h-1);return (p[yy*w+xx]*(1-fx)+p[yy*w+x2]*fx)*(1-fy)+(p[y2*w+xx]*(1-fx)+p[y2*w+x2]*fx)*fy;}
    static double pxParam(DetectionProfiles.Parameters p,String key,double pixelSize){double v=p.get(key);double ref=p.get("calibration.reference_um_per_px");if(p.get("calibration.scale_aware")>=.5&&ref>0&&Double.isFinite(pixelSize)&&pixelSize>0)v*=ref/pixelSize;return v;}
    static int intParam(DetectionProfiles.Parameters p,String key,double pixelSize){return Math.max(1,(int)Math.round(pxParam(p,key,pixelSize)));}
    public static Roi propose(ImagePlus imp,double sx,double sy){return propose(imp,sx,sy,Double.NaN,false,DetectionProfiles.localReference());}
    static Roi propose(ImagePlus imp,double sx,double sy,double pixelSize){return propose(imp,sx,sy,pixelSize,false,DetectionProfiles.localReference());}
    static double radialChange(double diameter,double scale,double low,double high){return radialChange(diameter,scale,low,high,3);}
    static double radialChange(double diameter,double scale,double low,double high,double maxShift){if(!Double.isFinite(scale)||scale<=0)return 0;double size=diameter*scale;double change=(Math.max(low,Math.min(high,size))-size)/(2*scale);return Math.max(-maxShift,Math.min(maxShift,change));}
    static Roi propose(ImagePlus imp,double sx,double sy,double pixelSize,boolean postCooling){return propose(imp,sx,sy,pixelSize,postCooling,DetectionProfiles.localReference());}
    static Roi propose(ImagePlus imp,double sx,double sy,double pixelSize,boolean postCooling,DetectionProfiles.Parameters params){
        return propose(imp,sx,sy,pixelSize,postCooling,params,null);
    }
    static final class ProposalPass { boolean second; double initialArea=Double.NaN; }
    static Roi propose(ImagePlus imp,double sx,double sy,double pixelSize,boolean postCooling,DetectionProfiles.Parameters params,ProposalPass pass){
        if(!params.guidance.isEmpty())return AssistedEdge.propose(imp,sx,sy,pixelSize,params);
        if(!DetectionProfiles.completeDimensions(params.v))
            throw new ProposalException(PortableProjects.t("Configure os limites e confirme o perfil no projeto antes da proposta automática.","Set dimensional limits and confirm the project profile before automatic proposals."));
        if(params.get("geometry.v1")!=0)return traceEdge(imp,sx,sy,Double.NaN,false,params);
        Roi initial=traceEdge(imp,sx,sy,Double.NaN,false,params);
        if(!Double.isFinite(pixelSize)||pixelSize<=0)return initial;
        Rectangle bounds=initial.getBounds();int pixels=0;
        for(int y=bounds.y;y<bounds.y+bounds.height;y++)for(int x=bounds.x;x<bounds.x+bounds.width;x++)if(initial.contains(x,y))pixels++;
        double area=pixels*pixelSize*pixelSize;
        if(pass!=null)pass.initialArea=area;
        if(area>=params.get("area.min.um2")&&area<=params.get("area.max.um2"))return initial;
        if(pass!=null)pass.second=true;
        return traceEdge(imp,sx,sy,pixelSize,postCooling,params);
    }
    static Roi firstEdge(ImagePlus im,double x,double y,DetectionProfiles.Parameters p){
        return traceEdge(im,x,y,Double.NaN,false,p);
    }
    private static Roi traceEdge(ImagePlus imp,double sx,double sy,double pixelSize,boolean postCooling,DetectionProfiles.Parameters p){
        if(imp.getBitDepth()!=24||sx<0||sy<0||sx>=imp.getWidth()||sy>=imp.getHeight())throw new ProposalException(UiText.get("Imagem/clique inválido"));
        int window=intParam(p,"window.radius.px",pixelSize);int x0=Math.max(0,(int)sx-window),y0=Math.max(0,(int)sy-window),w=Math.min(imp.getWidth(),(int)sx+window+1)-x0,h=Math.min(imp.getHeight(),(int)sy+window+1)-y0;double lx=sx-x0,ly=sy-y0;
        float[] a=new float[w*h],L=new float[w*h];ImageProcessor ip=imp.getProcessor();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int rgb=ip.getPixel(x+x0,y+y0);double r=linear((rgb>>16)&255),g=linear((rgb>>8)&255),b=linear(rgb&255);double xx=(.4124564*r+.3575761*g+.1804375*b)/.95047,yy=.2126729*r+.7151522*g+.072175*b;double fy=labf(yy);a[y*w+x]=(float)(500*(labf(xx)-fy)+128);L[y*w+x]=(float)((116*fy-16)*2.55);}
        FloatProcessor ap=new FloatProcessor(w,h,a),lp=new FloatProcessor(w,h,L);GaussianBlur blur=new GaussianBlur();double sigma=p.get("gaussian.sigma.px");blur.blurGaussian(ap,sigma,sigma,.01);blur.blurGaussian(lp,sigma,sigma,.01);a=(float[])ap.getPixels();L=(float[])lp.getPixels();
        int sectors=Math.max(1,(int)Math.round(p.get("background.sectors"))),coreRadius=intParam(p,"core.radius.px",pixelSize),innerRadius=intParam(p,"background.inner_radius.px",pixelSize),outerMax=intParam(p,"background.outer_max_radius.px",pixelSize);if(!p.v.containsKey("background.outer_max_radius.px"))outerMax=intParam(p,"background.outer_radius.px",pixelSize);
        List<Double> inner=new ArrayList<Double>(),outer=new ArrayList<Double>();@SuppressWarnings("unchecked") List<Double>[] outerBySector=(List<Double>[])new List[sectors];for(int i=0;i<sectors;i++)outerBySector[i]=new ArrayList<Double>();
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){double d=Math.hypot(x-lx,y-ly);if(d<=coreRadius)inner.add((double)a[y*w+x]);if(d>=innerRadius&&d<=outerMax){double v=a[y*w+x];outer.add(v);outerBySector[angleSector(x,y,lx,ly,sectors)].add(v);}}
        if(inner.isEmpty()||outer.size()<p.get("background.min_samples"))throw new ProposalException(UiText.get("Pouco fundo próximo ao clique"));
        double core=median(inner),bg=median(outer),contrast=core-bg;if(contrast<p.get("contrast.min"))throw new ProposalException(UiText.get("Pouco contraste rosado; tente mais ao centro"));
        double[] rawBg=new double[sectors],localBg=new double[sectors],targetBySector=new double[sectors],contrastBySector=new double[sectors];
        for(int i=0;i<sectors;i++)rawBg[i]=outerBySector[i].size()>=p.get("background.min_sector_samples")?median(outerBySector[i]):bg;
        double bgMean=0;for(double value:rawBg)bgMean+=value;bgMean/=sectors;double bgVariance=0;for(double value:rawBg)bgVariance+=(value-bgMean)*(value-bgMean);bgVariance/=sectors;
        double sectorAdaptation=Math.max(0,Math.min(1,(Math.sqrt(bgVariance)-p.get("background.sector_variance_start"))/p.get("background.sector_variance_span")));
        int smoothRadius=(int)Math.round(p.get("background.smoothing.radius.sectors"));double smoothDenom=(smoothRadius+1.0)*(smoothRadius+1.0);
        for(int i=0;i<sectors;i++){
            double smoothed=0;for(int j=-smoothRadius;j<=smoothRadius;j++)smoothed+=(smoothRadius+1-Math.abs(j))*rawBg[(i+j+sectors)%sectors];
            localBg[i]=bg+sectorAdaptation*(smoothed/smoothDenom-bg);if(core-localBg[i]<p.get("contrast.min"))localBg[i]=bg;
            contrastBySector[i]=core-localBg[i];targetBySector[i]=localBg[i]+(p.get("threshold.fraction")+p.get("threshold.sector_fraction")*sectorAdaptation)*contrastBySector[i];
        }
        int maskRadius=intParam(p,"mask.radius.px",pixelSize);boolean[] mask=new boolean[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++){int sector=angleSector(x,y,lx,ly,sectors);mask[y*w+x]=a[y*w+x]>=targetBySector[sector]&&Math.hypot(x-lx,y-ly)<=maskRadius;}
        int morphOpen=intParam(p,"morphology.open.radius.px",pixelSize),morphClose=intParam(p,"morphology.close.radius.px",pixelSize);mask=morph(morph(mask,w,h,morphOpen,true),w,h,morphOpen,false);mask=morph(morph(mask,w,h,morphClose,false),w,h,morphClose,true);
        int seed=Math.min(h-1,(int)Math.round(ly))*w+Math.min(w-1,(int)Math.round(lx));if(!mask[seed]){double seedRadius=pxParam(p,"seed.search_radius.px",pixelSize),best=seedRadius*seedRadius;seed=-1;for(int y=0;y<h;y++)for(int x=0;x<w;x++){double d=(x-lx)*(x-lx)+(y-ly)*(y-ly);if(mask[y*w+x]&&d<best){best=d;seed=y*w+x;}}}if(seed<0)throw new ProposalException(UiText.get("Sem região próxima ao clique"));
        boolean[] used=new boolean[w*h];int[] queue=new int[w*h];int head=0,tail=0;queue[tail++]=seed;used[seed]=true;while(head<tail){int q=queue[head++],x=q%w,y=q/w;for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){int xx=x+dx,yy=y+dy;if(xx<0||yy<0||xx>=w||yy>=h)continue;int k=yy*w+xx;if(mask[k]&&!used[k]){used[k]=true;queue[tail++]=k;}}}
        if(tail<p.get("component.min_pixels"))throw new ProposalException(UiText.get("Região muito pequena"));double cx=0,cy=0;for(int i=0;i<tail;i++){cx+=queue[i]%w;cy+=queue[i]/w;}cx/=tail;cy/=tail;
        double varianceFloor=p.get("ellipse.variance_floor"),vx=varianceFloor,vy=varianceFloor,vxy=0;for(int i=0;i<tail;i++){double x=queue[i]%w-cx,y=queue[i]/w-cy;vx+=x*x/tail;vy+=y*y/tail;vxy+=x*y/tail;}double delta=Math.hypot(vx-vy,2*vxy),ev1=(vx+vy+delta)/2,ev2=(vx+vy-delta)/2;
        if(ev2<=0)throw new ProposalException(UiText.get("Forma degenerada"));double major=Math.sqrt(4*tail/Math.PI*Math.sqrt(ev1/ev2)),minor=4*tail/Math.PI/major,angle=.5*Math.atan2(2*vxy,vx-vy);if(p.get("geometry.v1")==0&&(minor<pxParam(p,"ellipse.min_minor.px",pixelSize)||major>pxParam(p,"ellipse.max_major.px",pixelSize)))throw new ProposalException(UiText.get("Região não parece uma cabeça isolada"));
        double taper=0;
        if(p.get("geometry.v1")==HeadGeometry.ROUND.ordinal()){
            double radiusDiameter=Math.sqrt(major*minor);
            major=Math.sqrt(major*radiusDiameter);minor=Math.sqrt(minor*radiusDiameter);
        }else if(p.get("geometry.v1")==HeadGeometry.ELONGATED.ordinal()){
            double[] fit=HeadGeometry.elongated(queue,tail,w,cx,cy,angle,major,minor);
            major=fit[0];minor=fit[1];cx+=fit[2]*Math.cos(angle);cy+=fit[2]*Math.sin(angle);taper=fit[3];
        }
        int N=Math.max(8,(int)Math.round(p.get("contour.angles")));double offMin=pxParam(p,"search.offset.min.px",pixelSize),offMax=pxParam(p,"search.offset.max.px",pixelSize),offStep=pxParam(p,"search.offset.step.px",pixelSize);if(offStep<=0)offStep=.5;int K=Math.max(2,(int)Math.round((offMax-offMin)/offStep)+1);double[][] px=new double[N][K],py=new double[N][K],cost=new double[N][K];
        double lengthShift=radialChange(major,pixelSize,postCooling?p.get("length.post_cooling.min.um"):p.get("length.min.um"),p.get("length.max.um"),pxParam(p,"length.shift.max.px",pixelSize));double widthShift=radialChange(minor,pixelSize,postCooling?p.get("width.post_cooling.min.um"):p.get("width.min.um"),p.get("width.max.um"),pxParam(p,"length.shift.max.px",pixelSize));
        for(int i=0;i<N;i++){double theta=i*2*Math.PI/N,cos=Math.cos(theta),sin=Math.sin(theta);double ex=major/2*cos,ey=minor/2*sin*(1+taper*cos),dx=ex*Math.cos(angle)-ey*Math.sin(angle),dy=ex*Math.sin(angle)+ey*Math.cos(angle),len=Math.hypot(dx,dy),ux=dx/len,uy=dy/len;double shift=lengthShift*cos*cos+widthShift*sin*sin;
            for(int k=0;k<K;k++){double off=offMin+k*offStep,x=cx+dx+off*ux,y=cy+dy+off*uy;px[i][k]=x;py[i][k]=y;double chroma=sample(a,w,h,x,y),light=sample(L,w,h,x,y),darkProbe=pxParam(p,"score.dark_probe.px",pixelSize);double dark=light-(sample(L,w,h,x-darkProbe*ux,y-darkProbe*uy)+sample(L,w,h,x+darkProbe*ux,y+darkProbe*uy))/2;int sector=(int)(theta*sectors/(2*Math.PI));double localTarget=targetBySector[sector],localContrast=contrastBySector[sector];double score=Math.pow((chroma-localTarget)/Math.max(localContrast*p.get("score.chroma_fraction"),p.get("score.chroma_min")),2)+p.get("score.dark_weight")*dark/p.get("score.dark_scale")+p.get("score.offset_penalty")*off*off;
                double edgeProbe=pxParam(p,"background.edge_probe.px",pixelSize);double radialDrop=sample(a,w,h,x-edgeProbe*ux,y-edgeProbe*uy)-sample(a,w,h,x+edgeProbe*ux,y+edgeProbe*uy);score-=p.get("background.edge_weight")*sectorAdaptation*Math.max(0,Math.min(p.get("background.edge_cap"),radialDrop/Math.max(p.get("score.chroma_min"),localContrast*p.get("background.contrast_fraction"))));
                if(shift!=0){double gradProbe=pxParam(p,"score.gradient_probe.px",pixelSize);double fall=sample(a,w,h,x-gradProbe*ux,y-gradProbe*uy)-sample(a,w,h,x+gradProbe*ux,y+gradProbe*uy);double weight=.32/(1+Math.max(0,fall)/Math.max(1,contrast*p.get("score.chroma_fraction")));score+=weight*(Math.pow(off-shift,2)-off*off);}cost[i][k]=score;}}
        double bestScore=Double.POSITIVE_INFINITY;int[] path=null;double smooth=p.get("search.prior_smoothness");for(int start=0;start<K;start++){double[] dp=new double[K];Arrays.fill(dp,Double.POSITIVE_INFINITY);dp[start]=cost[0][start];int[][] back=new int[N][K];for(int i=1;i<N;i++){double[] next=new double[K];Arrays.fill(next,Double.POSITIVE_INFINITY);for(int k=0;k<K;k++)for(int prev=0;prev<K;prev++){double v=dp[prev]+smooth*(prev-k)*(prev-k)+cost[i][k];if(v<next[k]){next[k]=v;back[i][k]=prev;}}dp=next;}for(int end=0;end<K;end++){double score=dp[end]+smooth*(end-start)*(end-start);if(score<bestScore){bestScore=score;path=new int[N];path[N-1]=end;for(int i=N-1;i>0;i--)path[i-1]=back[i][path[i]];}}}
        float[] xx=new float[N],yy=new float[N];for(int i=0;i<N;i++){double sum=0,x=0,y=0;for(int j=-3;j<=3;j++){double weight=Math.exp(-j*j/2.0);int k=(i+j+N)%N;sum+=weight;x+=px[k][path[k]]*weight;y+=py[k][path[k]]*weight;}xx[i]=(float)(x/sum+x0);yy[i]=(float)(y/sum+y0);}PolygonRoi roi=new PolygonRoi(xx,yy,N,Roi.POLYGON);roi.setStrokeColor(Color.yellow);return roi;
    }

}
