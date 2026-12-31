package spermtracej.v088test;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import javax.swing.table.*;

/** Project identity plus access to versioned species, stain, and combined profiles. */
final class SpeciesSettings {
    static final String REFERENCE_SPECIES="Sapajus apella",REFERENCE_STAIN="Eosina-Nigrosina",DEFAULT_PROFILE=DetectionProfiles.REFERENCE_COMBO;
    String species="",stain="",profileId=DetectionProfiles.UNCONFIGURED,profileStatus=DetectionProfiles.UNCONFIGURED,profileSnapshot="",speciesProfileId="",stainProfileId="";int profileVersion;
    DetectionProfiles repository;
    DetectionProfiles.Parameters parameters=new DetectionProfiles.Parameters();
    private final java.util.List<String> speciesList=new ArrayList<String>(),stainList=new ArrayList<String>();
    String profileUse="";
    JButton addSp,addDye,rename,duplicates;
    String explicitSpecies="",explicitStain="",rememberReference="";
    String taxonomyDataSnapshot="";private JComboBox<String> speciesBox,stainBox;private JLabel statusLabel,titleLabel,speciesLabel,stainLabel,warningLabel;private JButton profilesButton,taxonomyButton,morphologyButton,okButton,cancelButton,languageButton,smallerButton,largerButton;private JDialog settingsDialog;private SpermPanel theme;private boolean profileModified;private String editingOriginalSpecies,editingOriginalStain,editingOriginalProfile;
    static boolean sameTaxon(String raw,String target){
        if(raw==null||target.isEmpty())return false;
        Properties cat=new Properties();
        if(catalogFile().exists())try{cat=catalog(Files.readAllBytes(catalogFile().toPath()));}catch(Exception e){return false;}
        Set<String> names=new LinkedHashSet<>(Arrays.asList(cat.getProperty("species","").split("[|]")));
        names.addAll(Arrays.asList(REFERENCE_SPECIES,"Bos taurus","Canis lupus familiaris","Felis catus","Sus scrofa domesticus","Rattus norvegicus"));
        for(String k:cat.stringPropertyNames())if(k.startsWith("species.renamed."))names.add(k.substring("species.renamed.".length()));
        Set<String> matches=new HashSet<>();boolean exact=false;
        for(String n:names){
            String tech=cat.getProperty("species.technical."+id(n),id(n));
            if(id(raw).equals(id(n))||CatalogLabels.fold(raw).equals(CatalogLabels.fold(n)))matches.add(tech);
            if(CatalogLabels.spaces(raw).equalsIgnoreCase(CatalogLabels.spaces(n))&&tech.equals(target))exact=true;
        }
        return exact&&matches.size()==1;
    }
    static String taxonIdentity(String name){
        Properties cat=new Properties();
        if(catalogFile().isFile())try{cat=catalog(Files.readAllBytes(catalogFile().toPath()));}catch(Exception ex){throw new IllegalStateException(ex);}
        return cat.getProperty("species.uuid."+id(name),UUID.nameUUIDFromBytes(("SpermTraceJ:species:"+id(name)).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString());
    }
    private static File catalogFile(){return new File(new File(System.getProperty("user.home"),".sperm-morphometry"),"catalog.properties");}
    String catalogIssue="";
    SpeciesSettings(){
        try{loadCatalog();repository=new DetectionProfiles();unbind();}
        catch(IllegalStateException e){
            catalogIssue=e.getMessage();if(repository==null)repository=DetectionProfiles.unavailable(catalogIssue);parameters=new DetectionProfiles.Parameters();profileSnapshot="";
            if(!GraphicsEnvironment.isHeadless())SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(null,catalogIssue));
        }
    }
    SpeciesSettings copy(){SpeciesSettings x=new SpeciesSettings();x.profileUse=profileUse;x.rememberReference=rememberReference;x.species=species;x.stain=stain;x.profileId=profileId;x.profileStatus=profileStatus;x.profileSnapshot=profileSnapshot;x.profileVersion=profileVersion;x.speciesProfileId=speciesProfileId;x.stainProfileId=stainProfileId;x.repository=repository;x.parameters=parameters;x.projectTaxonomy.putAll(projectTaxonomy);return x;}
    SpeciesSettings forNewProject(){
        SpeciesSettings next=copy();
        next.projectTaxonomy.clear();next.unbind();
        return next;
    }
    static String id(String s){return s.toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$","");}
    void resolve(){String sid=speciesKey(species),tid=id(stain);DetectionProfiles.Profile p=repository.combination(sid,tid);profileId=repository.combinationId(sid,tid);profileStatus=repository.status(sid,tid);profileVersion=p==null?0:p.version;speciesProfileId=p!=null&&!p.speciesProfileId.isEmpty()?p.speciesProfileId:(repository.component("species",sid)==null?"":repository.component("species",sid).id);stainProfileId=p!=null&&!p.stainProfileId.isEmpty()?p.stainProfileId:(repository.component("stain",tid)==null?"":repository.component("stain",tid).id);if(LegacyProfileGate.matches(profileId)){speciesProfileId="";stainProfileId="";}if(DetectionProfiles.NONE.equals(speciesProfileId))speciesProfileId="";
        if(DetectionProfiles.NONE.equals(stainProfileId))stainProfileId="";
        parameters=p==null||(!LegacyProfileGate.matches(p)&&!repository.configured(sid,tid))?new DetectionProfiles.Parameters():repository.effective(sid,tid);profileSnapshot=parameters.snapshot();}
    private static final java.util.regex.Pattern CATALOG_KEYS=java.util.regex.Pattern.compile(
        "species|stains|species\\.(renamed|uuid|technical)\\..+|taxonomy\\..+|stain\\..+");
    private byte[] catalogDisk;
    private static Properties catalog(byte[] bytes)throws IOException{
        Properties p=new Properties();p.load(new ByteArrayInputStream(bytes));
        FileContract.requireKnown(p,CATALOG_KEYS,"catalog.properties");
        if(!p.containsKey("species")&&!p.containsKey("stains"))throw FileContract.incompatible("catalog.properties");
        return p;
    }
    private void loadCatalog(){speciesList.add(REFERENCE_SPECIES);speciesList.add("Bos taurus");speciesList.add("Canis lupus familiaris");speciesList.add("Felis catus");speciesList.add("Sus scrofa domesticus");speciesList.add("Rattus norvegicus");stainList.add(REFERENCE_STAIN);stainList.add("Rosa Bengala");File f=catalogFile();if(Files.notExists(f.toPath()))return;try{catalogDisk=Files.readAllBytes(f.toPath());Properties p=catalog(catalogDisk);readList(p,"species",speciesList);readList(p,"stains",stainList);speciesList.removeIf(n->p.containsKey("species.renamed."+n));}catch(Exception ex){throw new IllegalStateException(t("Catálogo ilegível. Arquivo preservado.","Unreadable catalog. File preserved."),ex);}}
    private static void readList(Properties p,String k,java.util.List<String> out){String v=p.getProperty(k);if(v!=null)for(String x:v.split("\\|"))if(!x.trim().isEmpty()&&!out.contains(x.trim()))out.add(x.trim());}
    private void saveCatalog(boolean applyMorphology){Properties p=loadTaxonomy();if(applyMorphology)p.putAll(catalogHeadUpdates);p.setProperty("species",join(speciesList));p.setProperty("stains",join(stainList));for(String n:speciesList)stableTaxonId(p,n);saveTaxonomy(p);}

    private static String join(java.util.List<String> a){StringBuilder b=new StringBuilder();for(String s:a){if(b.length()>0)b.append('|');b.append(s.replace('|',' '));}return b.toString();}
    private String t(String pt,String en){return UiText.english?en:pt;}
    MeasurementPhase.Controls phaseControls;
    private JLabel catalogHint;
    boolean edit(SpermPanel panel,boolean english,MeasurementPhase.Controls phases){if(!catalogIssue.isEmpty()){JOptionPane.showMessageDialog(panel.app.frame,catalogIssue);return false;}accepted=false;UiText.english=english;
        JPanel root=settingsBody(panel,phases);
        settingsDialog=new JDialog(panel.app.frame,"",Dialog.ModalityType.APPLICATION_MODAL);PluginWindowIcon.apply(settingsDialog);catalogOwner=settingsDialog;settingsDialog.setName("species-stain-dialog");settingsDialog.setContentPane(root);settingsDialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);settingsDialog.getRootPane().setDefaultButton(okButton);settingsDialog.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){stopThemeTimer();}});updateText();updateStatus();applyTheme();
        themeTimer=new javax.swing.Timer(300,e->{String sig=theme.themeSignature();if(!sig.equals(themeSignature)){themeSignature=sig;applyTheme();updateText();}});themeSignature=theme.themeSignature();themeTimer.start();sizeSettings();settingsDialog.setVisible(true);return accepted;
    }
    JPanel settingsBody(SpermPanel panel,MeasurementPhase.Controls phases){
        theme=panel;phaseControls=phases;
        profileModified=false;editingOriginalSpecies=species;editingOriginalStain=stain;editingOriginalProfile=profileId;
        speciesBox=new JComboBox<String>(speciesList.toArray(new String[0]));speciesBox.setEditable(true);speciesBox.setSelectedItem(species);speciesBox.setToolTipText(t("Digite o nome científico ou popular para localizar a espécie.","Type a scientific or common name to find the species."));
        stainBox=new JComboBox<String>(stainList.toArray(new String[0]));stainBox.setEditable(true);configureCatalogStains(stainBox);stainBox.setSelectedItem(stain);
        speciesLabel=panel.label("",12,true);stainLabel=panel.label("",12,true);statusLabel=panel.secondaryLabel("",12,true);warningLabel=panel.label("",11,false);
        JLabel registrationHint=panel.label("",11,false);
        registrationHint.setName("catalog-persistence");
        catalogHint=registrationHint;
        profilesButton=panel.action("profiles-open","","lucide/settings-2",false,()->manageProfiles());taxonomyButton=panel.action("species-taxonomy","","lucide/network",false,()->editTaxonomy());morphologyButton=panel.action("species-morphology","","lucide/shapes",false,()->editMorphology());okButton=panel.action("settings-ok","","lucide/check",true,()->finish(true));cancelButton=panel.action("settings-cancel","","lucide/circle-x",false,()->finish(false));languageButton=panel.action("settings-language","",null,false,()->{UiText.english=!UiText.english;ij.Prefs.set("asma.sperm.english",UiText.english);Object draft=stainBox.getEditor().getItem();stainBox.getEditor().setItem(draft);stainBox.repaint();theme.render();updateText();applyTheme();});
        addSp=panel.action("register-species","","lucide/badge-plus",false,()->addSpecies());
        addDye=panel.action("register-stain","","lucide/droplets",false,()->addStain());
        rename=panel.icon("rename-species","Renomear espécie","Rename species","lucide/file-pen-line",()->saveSpeciesName());
        duplicates=panel.icon("review-identities","Revisar duplicatas","Review duplicates","lucide/copy-plus",()->reviewDuplicates());
        addSp.setPreferredSize(null);addDye.setPreferredSize(null);
        listen(speciesBox);listen(stainBox);
        JPanel root=new JPanel(new BorderLayout(0,9));root.setBorder(new EmptyBorder(12,14,12,14));root.setName("species-settings-root");root.setBackground(panel.color(0));
        titleLabel=panel.label("",16,true);titleLabel.setName("species-settings-title");root.add(titleLabel,BorderLayout.NORTH);
        JPanel form=new SettingsForm();form.setOpaque(false);GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(4,5,4,5);c.fill=GridBagConstraints.HORIZONTAL;
        c.gridx=0;c.gridy=0;c.weightx=0;c.gridwidth=1;form.add(speciesLabel,c);c.gridx=1;c.weightx=1;c.gridwidth=1;
        speciesBox.setPreferredSize(new Dimension(260,34));form.add(speciesBox,c);c.gridx=2;c.weightx=0;form.add(addSp,c);c.gridx=3;form.add(rename,c);
        c.gridx=0;c.gridy=1;c.gridwidth=1;c.weightx=0;form.add(stainLabel,c);
        c.gridx=1;c.weightx=1;c.gridwidth=1;stainBox.setPreferredSize(new Dimension(260,34));form.add(stainBox,c);c.gridx=2;c.weightx=0;form.add(addDye,c);c.gridx=3;form.add(duplicates,c);
        speciesLabel.setLabelFor(speciesBox);stainLabel.setLabelFor(stainBox);
        c.gridx=0;c.gridy=2;c.gridwidth=4;c.weightx=1;form.add(catalogHint,c);
        c.gridy=3;form.add(statusLabel,c);c.gridy=4;
        JPanel metadata=new JPanel(new GridLayout(1,2,10,0));metadata.setOpaque(false);
        metadata.add(taxonomyButton);metadata.add(morphologyButton);form.add(metadata,c);c.gridx=0;c.gridy=5;c.gridwidth=4;form.add(profilesButton,c);c.gridy=6;form.add(warningLabel,c);c.gridy=7;form.add(phases,c);
        JScrollPane settingsScroll=new JScrollPane(form,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        settingsScroll.setBorder(null);root.add(settingsScroll,BorderLayout.CENTER);
        okButton.putClientProperty("reportPrimary",Boolean.TRUE);
        JPanel footer=new JPanel(new BorderLayout(6,4));footer.setOpaque(false);JPanel left=new JPanel(new FlowLayout(FlowLayout.LEFT,4,0));left.setOpaque(false);smallerButton=panel.action("settings-font-less","A−",null,false,()->{theme.adjustFont(-1);applyTheme();});largerButton=panel.action("settings-font-more","A+",null,false,()->{theme.adjustFont(1);applyTheme();});left.add(languageButton);left.add(smallerButton);left.add(largerButton);JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));right.setOpaque(false);right.add(cancelButton);right.add(okButton);footer.add(left,BorderLayout.WEST);footer.add(right,BorderLayout.EAST);root.add(footer,BorderLayout.SOUTH);
        for(JButton button:new JButton[]{languageButton,smallerButton,largerButton,cancelButton,okButton})button.setPreferredSize(null);
        return root;
    }

    static final class SettingsForm extends JPanel implements Scrollable {
        SettingsForm(){super(new GridBagLayout());}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
        public int getScrollableUnitIncrement(Rectangle view,int axis,int direction){return getFontMetrics(getFont()).getHeight();}
        public int getScrollableBlockIncrement(Rectangle view,int axis,int direction){return Math.max(1,view.height-getFontMetrics(getFont()).getHeight());}
    }

    static Dimension openingSize(Dimension available,Dimension packed){
        return new Dimension(Math.min(available.width,Math.max(800,Math.min(packed.width+24,available.width*9/10))),
            Math.min(available.height,Math.max(520,Math.min(packed.height+12,available.height*94/100))));
    }
    private void sizeSettings(){
        GraphicsConfiguration gc=settingsDialog.getGraphicsConfiguration();
        Rectangle usable=new Rectangle(gc.getBounds());
        Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        usable.x+=insets.left;usable.y+=insets.top;
        usable.width-=insets.left+insets.right;usable.height-=insets.top+insets.bottom;
        settingsDialog.pack();
        settingsDialog.setMinimumSize(new Dimension(Math.min(760,usable.width),Math.min(320,usable.height)));
        settingsDialog.setSize(openingSize(usable.getSize(),settingsDialog.getSize()));
        settingsDialog.setLocationRelativeTo(theme.app.frame);
        settingsDialog.setLocation(Math.max(usable.x,Math.min(settingsDialog.getX(),usable.x+usable.width-settingsDialog.getWidth())),
            Math.max(usable.y,Math.min(settingsDialog.getY(),usable.y+usable.height-settingsDialog.getHeight())));
    }
    private javax.swing.Timer themeTimer;private String themeSignature="";private boolean accepted;
    private void stopThemeTimer(){if(themeTimer!=null)themeTimer.stop();}
    private void listen(JComboBox<String> box){box.addActionListener(e->updateStatus());if(box.getEditor().getEditorComponent() instanceof JTextField)((JTextField)box.getEditor().getEditorComponent()).getDocument().addDocumentListener(new DocumentListener(){public void insertUpdate(DocumentEvent e){updateStatus();}public void removeUpdate(DocumentEvent e){updateStatus();}public void changedUpdate(DocumentEvent e){updateStatus();}});}
    private void finish(boolean ok){
        try{if(ok&&!applySettings())return;}catch(Exception ex){JOptionPane.showMessageDialog(settingsDialog,ex.getMessage());return;}
        accepted=ok;
        settingsDialog.dispose();
    }
    boolean knownSelection(String sp,String dye){
        // A project can have a historical name that is absent from the local catalog.
        return (speciesList.contains(sp)||sp.equals(editingOriginalSpecies))&&
            (stainList.contains(dye)||dye.equals(editingOriginalStain));
    }
    void unbind(){
        profileId=profileStatus=DetectionProfiles.UNCONFIGURED;profileVersion=0;profileUse="";
        speciesProfileId=stainProfileId="";parameters=new DetectionProfiles.Parameters();profileSnapshot=parameters.snapshot();
    }
    static void hint(JButton b,String s){b.setToolTipText(s);b.getAccessibleContext().setAccessibleName(s);}
    static void label(JButton b,String s){b.setText(s);hint(b,s);}
    boolean original(String sp,String st){return speciesKey(sp).equals(speciesKey(editingOriginalSpecies))&&st.equals(editingOriginalStain);}
    private boolean readSelection(){
        String sp=canonicalSpecies(String.valueOf(speciesBox.getEditor().getItem()).trim());
        String dye=canonicalStain(String.valueOf(stainBox.getEditor().getItem()));
        if(sp.isEmpty()||dye.isEmpty()){if(settingsDialog!=null)JOptionPane.showMessageDialog(settingsDialog,t("Escolha a espécie e a coloração.","Choose species and stain."));return false;}
        if(matches(sp,true).size()>1&&!sp.equals(explicitSpecies)){
            sp=chooseIdentity(matches(sp,true),true);if(sp==null)return false;speciesBox.setSelectedItem(sp);
        }
        if(matches(dye,false).size()>1&&!dye.equals(explicitStain)){
            dye=chooseIdentity(matches(dye,false),false);if(dye==null)return false;stainBox.setSelectedItem(dye);
        }
        if(!knownSelection(sp,dye)){
            if(settingsDialog!=null)JOptionPane.showMessageDialog(settingsDialog,t("Use Cadastrar espécie ou Cadastrar coloração para registrar um nome novo.","Choose Register species or Register stain for a new name."));
            return false;
        }
        species=sp;stain=dye;return true;
    }
    boolean applySettings(){
        if(!readSelection())return false;
        if(!phaseControls.validTreatment()){
            if(settingsDialog!=null)JOptionPane.showMessageDialog(settingsDialog,t(
                "Informe o tratamento da imagem ou escolha Sem tratamento.","Enter the image treatment or choose No treatment."));
            return false;
        }
        if(settingsDialog!=null&&(!original(species,stain)||automaticProfileBlockReason()!=null||geometry()==HeadGeometry.MANUAL)&&
            ProfileTheme.choose(settingsDialog,t("A detecção ficará indisponível. A medição manual continua disponível.","Detection will remain unavailable. Manual measurement remains available."),
                t("Aplicar ao projeto","Apply to project"),theme,t("Voltar","Back"),t("Aplicar","Apply"))!=1)return false;
        saveCatalog(true);
        if(!original(species,stain))unbind();
        return true;
    }
    void updateText(){phaseControls.refresh();if(settingsDialog!=null)settingsDialog.setTitle(t("Espécie e coloração do projeto","Project species and stain"));titleLabel.setText(t("Configurações do projeto","Project settings"));speciesLabel.setText(t("Espécie","Species"));stainLabel.setText(t("Coloração","Stain"));label(addSp,t("Cadastrar espécie","Register species"));label(addDye,t("Cadastrar coloração","Register stain"));
        hint(rename,t("Renomear espécie","Rename species"));hint(duplicates,t("Revisar duplicatas","Review duplicates"));taxonomyButton.setText(t("Classificação taxonômica…","Taxonomic classification…"));morphologyButton.setText(t("Morfotipos…","Head shapes…"));okButton.setText(t("Aplicar ao projeto","Apply to project"));cancelButton.setText(t("Cancelar","Cancel"));languageButton.setText(UiText.english?"Português (BR)":"English");smallerButton.setText("A−");largerButton.setText("A+");updateStatus();}
    private void updateStatus(){
        if(statusLabel==null||speciesBox==null)return;
        String sp=canonicalSpecies(String.valueOf(speciesBox.getEditor().getItem()).trim());
        String st=canonicalStain(String.valueOf(stainBox.getEditor().getItem()));
        String sid=speciesKey(sp),tid=id(st);
        boolean found=false;
        for(DetectionProfiles.Profile p:repository.all())if(!p.archived&&"combined".equals(p.kind)&&sid.equals(p.species)&&tid.equals(p.stain)&&!LegacyProfileGate.matches(p)){found=true;break;}
        boolean bound=original(sp,st)&&profileVersion>0&&verifiable(profileSnapshot)&&!LegacyProfileGate.matches(profileId);
        boolean identified=knownSelection(sp,st)&&!sp.isEmpty()&&!st.isEmpty();
        profilesButton.setEnabled(identified);taxonomyButton.setEnabled(!sp.isEmpty());morphologyButton.setEnabled(identified);
        label(profilesButton,found?t("Conferir perfil","Review profile"):t("Criar configuração","Create configuration"));
        morphologyButton.setVisible(true);
        statusLabel.setText(!identified?t("Selecione a espécie e a coloração.","Select the species and stain."):(bound?t("Em uso neste projeto • v","In use in this project • v")+profileVersion+"   ":"")+
            (bound&&!parameters.guidance.isEmpty()&&geometry()!=HeadGeometry.MANUAL?Guidance.summary(parameters.guidance,false):bound&&DetectionProfiles.completeDimensions(parameters.v)&&geometry()!=HeadGeometry.MANUAL?t("• Limites completos","• Complete limits"):manualNotice()));
        statusLabel.setToolTipText(profileId);
        catalogHint.setText(t("Cadastros locais permanecem mesmo ao cancelar.","Local records remain even if you cancel."));
        warningLabel.setText(!repository.trail.problem.isEmpty()?repository.trail.problem:LegacyProfileGate.matches(profileId)?LegacyProfileGate.notice(profileSnapshot):
            t("Para detectar, confirme a versão do perfil e calibre a imagem.",
              "To detect, confirm the profile revision and calibrate the image."));
    }
    private static String escapeHtml(String value){
        return value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
    private void checkName(String name,java.util.List<String> names,String previous){
        if(id(name).isEmpty()||name.contains("|"))throw new IllegalArgumentException(t("Revise o nome informado.","Review the supplied name."));
        if(names==speciesList){
            Properties cat=loadTaxonomy();
            for(String k:cat.stringPropertyNames()){
                String alias=k.startsWith("species.renamed.")?k.substring(16):k.endsWith(".common.name")?cat.getProperty(k):"";
                if(!alias.isEmpty()&&(id(name).equals(id(alias))||CatalogLabels.fold(name).equals(CatalogLabels.fold(alias)))&&
                    !(previous!=null&&k.startsWith("species.renamed.")&&speciesKey(previous).equals(speciesKey(alias))))
                    throw new IllegalArgumentException(t("Nome histórico ou apelido: ","Historical name or alias: ")+alias);
            }
        }
        for(String item:names)if(!item.equals(previous)&&(id(item).equals(id(name))||CatalogLabels.fold(item).equals(CatalogLabels.fold(name))))
            throw new IllegalArgumentException(t("Nome já cadastrado ou identificador semelhante: ","Existing name or similar identifier: ")+item);
    }
    void registerSpecies(String name){
        checkName(name,speciesList,null);
        if(loadTaxonomy().containsKey("species.renamed."+name))throw new IllegalArgumentException(t("Nome histórico já registrado.","Historical name already registered."));
        speciesList.add(name);try{saveCatalog(false);}catch(RuntimeException ex){speciesList.remove(name);throw ex;}
    }
    private Window catalogOwner;
    private void saved(){updateStatus();JOptionPane.showMessageDialog(catalogOwner,t("Salvo no catálogo local. Use Aplicar ao projeto para confirmar a seleção.","Saved to local catalog. Use Apply to project to confirm selection."));}
    private void addSpecies(){
        String v=ask(t("Nome científico da espécie","Species scientific name"),"");
        if(v==null)return;
        try{v=CatalogLabels.spaces(v);
            if(useExisting(v,true))return;
            registerSpecies(v);setItems(speciesBox,speciesList,v);saved();}
        catch(RuntimeException ex){JOptionPane.showMessageDialog(catalogOwner,ex.getMessage());}
    }
    void renameSpecies(String previous,String name){
        if(!speciesList.contains(previous))throw new IllegalArgumentException(previous);
        if(previous.equals(name))return;
        checkName(name,speciesList,previous);
        Properties cat=loadTaxonomy();String uuid=stableTaxonId(cat,previous);
        if(cat.containsKey("species.uuid."+id(name))&&!uuid.equals(cat.getProperty("species.uuid."+id(name))))
            throw new IllegalArgumentException(t("Identidade de espécie já registrada.","Species identity already registered."));
        String technical=cat.getProperty("species.technical."+id(previous),id(previous));
        cat.setProperty("species.uuid."+id(name),uuid);cat.setProperty("species.technical."+id(name),technical);
        cat.setProperty("species.renamed."+previous,name);cat.remove("species.renamed."+name);
        int index=speciesList.indexOf(previous);speciesList.set(index,name);
        try{saveTaxonomy(cat);}catch(RuntimeException ex){speciesList.set(index,previous);throw ex;}
    }
    String speciesKey(String name){return loadTaxonomy().getProperty("species.technical."+id(name),id(name));}
    private void saveSpeciesName(){
        String previous=(String)JOptionPane.showInputDialog(catalogOwner,t("Espécie a renomear","Species to rename"),
            t("Renomear espécie","Rename species"),JOptionPane.PLAIN_MESSAGE,null,speciesList.toArray(),speciesBox.getSelectedItem());
        if(previous==null)return;
        String input=ask(t("Novo nome científico","New scientific name"),previous);
        if(input==null)return;
        String name=CatalogLabels.spaces(input);
        if(previous.equals(name))return;
        try{
            if(ProfileTheme.choose(catalogOwner,previous+" → "+name,t("Renomear a mesma espécie?","Rename the same species?"),theme,t("Cancelar","Cancel"),t("Renomear","Rename"))!=1)return;
            renameSpecies(previous,name);
            setItems(speciesBox,speciesList,name);saved();
        }catch(RuntimeException ex){JOptionPane.showMessageDialog(catalogOwner,ex.getMessage());}
    }
    void registerStain(String name,String description,String notes){
        name=CatalogLabels.stainKey(name,null);saveStain(name,name,"",description,notes);
    }
    void saveStain(String name,String local,String en,String description,String notes){
        Properties data=loadTaxonomy();String prefix="stain."+id(name)+".";
        for(String k:new String[]{"display","en"}){
            String old=data.getProperty(prefix+k,"");if(!old.isEmpty())data.setProperty(prefix+"alias."+CatalogLabels.fold(old),old);
        }
        data.setProperty(prefix+"display",local);data.setProperty(prefix+"en",en);
        boolean added=!stainList.contains(name);if(added){checkName(name,stainList,null);stainList.add(name);}
        data.setProperty(prefix+"description",description);data.setProperty(prefix+"notes",notes);try{saveTaxonomy(data);}catch(RuntimeException ex){if(added)stainList.remove(name);throw ex;}
    }
    private void addStain(){
        JComboBox<String> existing=new JComboBox<>();existing.addItem(t("Nova coloração","New stain"));for(String item:stainList)existing.addItem(item);configureCatalogStains(existing);
        JTextField translated=new JTextField(24),name=new JTextField(24),description=new JTextField(),notes=new JTextField();
        existing.addActionListener(e->{
            String key=existing.getSelectedIndex()==0?"":existing.getSelectedItem().toString();String prefix="stain."+id(key)+".";
            Properties cat=loadTaxonomy();name.setText(cat.getProperty(prefix+"display",key));translated.setText(cat.getProperty(prefix+"en",CatalogLabels.display(7,key,true)));description.setText(cat.getProperty(prefix+"description",""));notes.setText(cat.getProperty(prefix+"notes",""));
        });
        JPanel fields=new JPanel(new GridLayout(0,1,4,4));
        fields.add(existing);fields.add(new JLabel(t("Nome","Name")));fields.add(name);
        fields.add(new JLabel(t("Nome em inglês (opcional)","English name (optional)")));fields.add(translated);
        fields.add(new JLabel(t("Descrição (opcional)","Description (optional)")));fields.add(description);
        fields.add(new JLabel(t("Observações metodológicas (opcional)","Methodological notes (optional)")));fields.add(notes);
        styleTree(fields);
        if(ProfileTheme.confirm(catalogOwner,fields,t("Cadastrar coloração","Register stain"),theme)!=0)return;
        try{
            String key=CatalogLabels.stainKey(name.getText().trim(),stain);
            boolean adding=existing.getSelectedIndex()==0;
            if(!adding)key=existing.getSelectedItem().toString();
            String local=CatalogLabels.spaces(name.getText()),en=CatalogLabels.spaces(translated.getText());
            if(local.isEmpty()||local.contains("|")||en.contains("|"))throw new IllegalArgumentException(t("Revise o nome.","Review the name."));
            for(String value:new String[]{local,en})if(!value.isEmpty()){
                if(adding&&useExisting(value,false))return;
                for(String n:matches(value,false))if(!key.equals(n))throw new IllegalArgumentException(t("Nome já usado por ","Name in use by ")+n);
            }
            if(adding)checkName(key,stainList,null);
            saveStain(key,local,en,description.getText(),notes.getText());
            setItems(stainBox,stainList,key);saved();
        }catch(RuntimeException ex){JOptionPane.showMessageDialog(catalogOwner,ex.getMessage());}
    }
    private String ask(String label,String initial){final String[] result={null};JDialog dialog=new JDialog(catalogOwner,t("Catálogo","Catalog"),Dialog.ModalityType.APPLICATION_MODAL);PluginWindowIcon.apply(dialog);JPanel p=new JPanel(new BorderLayout(8,8));p.setBorder(new EmptyBorder(12,14,12,14));p.setBackground(theme.color(0));JLabel l=theme.label(label,12,true);JTextField f=new JTextField(initial);f.setPreferredSize(new Dimension(350,34));p.add(l,BorderLayout.NORTH);p.add(f,BorderLayout.CENTER);JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));buttons.setOpaque(false);JButton cancel=theme.icon("catalog-cancel","Cancelar","Cancel","lucide/circle-x",()->dialog.dispose());JButton save=theme.icon("catalog-save","Salvar","Save","lucide/check",()->{result[0]=f.getText();dialog.dispose();});buttons.add(cancel);buttons.add(save);p.add(buttons,BorderLayout.SOUTH);dialog.setContentPane(p);dialog.getRootPane().setDefaultButton(save);dialog.pack();dialog.setLocationRelativeTo(catalogOwner);javax.swing.Timer timer=new javax.swing.Timer(300,e->{styleTree(p);p.setBackground(theme.color(0));});timer.start();dialog.addWindowListener(new WindowAdapter(){public void windowClosed(WindowEvent e){timer.stop();}});dialog.setVisible(true);return result[0];}
    private void setItems(JComboBox<String> box,java.util.List<String> items,String selected){box.setModel(new DefaultComboBoxModel<String>(items.toArray(new String[0])));box.setEditable(true);box.setSelectedItem(selected);}
    private void manageProfiles(){
        if(!readSelection())return;
        speciesBox.setSelectedItem(species);stainBox.setSelectedItem(stain);
        repository=new DetectionProfiles();
        new ProfileManager(theme,settingsDialog).open();updateStatus();
    }
    private void applyTheme(){if(settingsDialog==null)return;styleTree(settingsDialog.getContentPane());settingsDialog.getContentPane().setBackground(theme.color(0));settingsDialog.validate();settingsDialog.repaint();}
    void styleTree(Component c){ProfileTheme.apply(c,theme);if(c instanceof JComponent){JComponent j=(JComponent)c;j.setFont(theme.font(12,c instanceof AbstractButton));if(c instanceof JLabel)j.setForeground(theme.color(2));if(c instanceof JTextField||c instanceof JComboBox){j.setForeground(theme.color(2));j.setBackground(theme.token("panel"));j.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(theme.token("border")),new EmptyBorder(4,6,4,6)));}if(c instanceof AbstractButton){AbstractButton b=(AbstractButton)c;b.setForeground(theme.color(2));Object swatch=j.getClientProperty("theme-swatch");b.setBackground(swatch instanceof Color?(Color)swatch:theme.color(1));b.setFocusPainted(true);b.setOpaque(false);b.setBorder(new EmptyBorder(4,8,4,8));}}if(c instanceof Container)for(Component child:((Container)c).getComponents())styleTree(child);}
    void restore(ProjetoSapajus.Data data){profileUse=data.profileUse;species=data.species;stain=data.stain;profileId=data.profileId;profileStatus=data.profileStatus;profileVersion=data.profileVersion;profileSnapshot=data.profileSnapshot;speciesProfileId=data.speciesProfileId;stainProfileId=data.stainProfileId;parameters=DetectionProfiles.Parameters.fromSnapshot(profileSnapshot);}
    String snapshot(){return profileSnapshot;}
    static boolean verifiable(String raw){
        if(raw==null||raw.isEmpty())return false;
        try{
            Properties props=new Properties(){
                public synchronized Object put(Object k,Object v){if(containsKey(k))throw new IllegalArgumentException();return super.put(k,v);}
            };
            props.load(new ByteArrayInputStream(Base64.getDecoder().decode(raw)));
            if(props.containsKey(Guidance.KEY))Guidance.read((String)props.remove(Guidance.KEY));
            for(String k:props.stringPropertyNames())if(!Double.isFinite(Double.parseDouble(props.getProperty(k))))return false;
            return props.keySet().containsAll(DetectionProfiles.Parameters.defaultValues().keySet());
        }catch(Exception ex){return false;}
    }
    String taxonomySnapshot(){Properties all=loadTaxonomy(),selected=new Properties();all.putAll(projectTaxonomy);String prefix="taxonomy."+stableTaxonId(all,species)+".";for(String k:all.stringPropertyNames())if(k.startsWith(prefix))selected.setProperty(k.substring(prefix.length()),all.getProperty(k));selected.putIfAbsent("stable.taxon.id",stableTaxonId(all,species));try{ByteArrayOutputStream b=new ByteArrayOutputStream();selected.store(b,"Species taxonomy and sperm head morphotype snapshot");return Base64.getEncoder().encodeToString(b.toByteArray());}catch(Exception ex){return "";}}
    DetectionProfiles.Parameters activeParameters(){return parameters;}
    String manualNotice(){return t("Medição manual disponível · Detecção automática indisponível","Manual measurement available · Automatic detection unavailable");}
    String automaticProfileBlockReason(){return LegacyProfileGate.matches(profileId)?
        LegacyProfileGate.notice(profileSnapshot):!verifiable(profileSnapshot)?t("Origem não verificável. Apenas edição manual até configurar o perfil.","Unverified source. Manual editing only until profile setup."):!parameters.guidance.isEmpty()?(Guidance.matches(this)?null:Guidance.invalid()):!DetectionProfiles.completeDimensions(parameters.v)?manualNotice()+t(". Complete os limites do perfil.",". Complete the profile limits."):null;}
    private String stableTaxonId(Properties p,String name){String key="species.uuid."+id(name),value=p.getProperty(key);if(value==null||value.trim().isEmpty()){value=UUID.nameUUIDFromBytes(("SpermTraceJ:species:"+id(name)).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();p.setProperty(key,value);}return value;}
    private String taxonKey(String field){return "taxonomy."+stableTaxId()+"."+field;}
    private String stableTaxId(){Properties p=loadTaxonomy();return stableTaxonId(p,species);}
    void restoreTaxonomySnapshot(String snapshot){projectTaxonomy.clear();String activePrefix=taxonKey("head.");
        projectTaxonomy.setProperty(activePrefix+"shape",REFERENCE_SPECIES.equals(species)?"ovalada":"indeterminada");
        projectTaxonomy.setProperty(activePrefix+"filiform","false");projectTaxonomy.setProperty(activePrefix+"alternative","false");
        for(int i=0;i<9;i++)projectTaxonomy.setProperty(activePrefix+"feature."+i,"false");
        if(snapshot==null||snapshot.isEmpty())return;try{Properties saved=new Properties();saved.load(new ByteArrayInputStream(Base64.getDecoder().decode(snapshot)));String prefix="taxonomy."+stableTaxId()+".";if(saved.containsKey("morphotypes")&&!saved.containsKey("head.shape")){
            Properties old=new Properties();old.setProperty(prefix+"morphotypes",saved.getProperty("morphotypes"));
            new MorphologyWindow(null,this,old,activePrefix).save();for(String k:old.stringPropertyNames())if(k.startsWith(activePrefix))projectTaxonomy.setProperty(k,old.getProperty(k));}
        for(String k:saved.stringPropertyNames())projectTaxonomy.setProperty(prefix+k,saved.getProperty(k));}catch(Exception ex){ij.IJ.log("SpermTraceJ: could not restore taxonomy snapshot");} }
    private void editTaxonomy(){if(readSelection())editMetadata(false);}
    private final Properties projectTaxonomy=new Properties();
    private final Properties catalogHeadUpdates=new Properties();
    String currentMorphology(){
        Properties all=loadTaxonomy();all.putAll(projectTaxonomy);
        return new MorphologyWindow(theme,this,all,taxonKey("head.")).descriptor();
    }
    HeadGeometry geometry(){
        Properties all=loadTaxonomy();all.putAll(projectTaxonomy);
        String prefix="taxonomy."+stableTaxonId(all,species)+".head.";
        String legacy=all.getProperty(prefix.substring(0,prefix.length()-5)+"morphotypes",REFERENCE_SPECIES.equals(species)?"Oval ou elíptica":"");
        String shape=all.getProperty(prefix+"shape",MorphologyWindow.ids[MorphologyWindow.legacyShape(legacy)]);
        return HeadGeometry.select(shape,Boolean.parseBoolean(all.getProperty(prefix+"filiform",String.valueOf(legacy.contains("Filiforme")))),Boolean.parseBoolean(all.getProperty(prefix+"alternative","false")));
    }
    private void editMorphology(){
        if(!readSelection())return;
        if(original(species,stain)&&profileVersion>0&&verifiable(profileSnapshot)&&!LegacyProfileGate.matches(profileId)){
            repository=new DetectionProfiles();
            ProfileManager manager=new ProfileManager(theme,settingsDialog);
            manager.directShape=true;manager.open();updateStatus();return;
        }
        String prefix=taxonKey("head.");
        Properties catalog=loadTaxonomy();
        catalog.putAll(projectTaxonomy);
        MorphologyWindow editor=new MorphologyWindow(theme,this,catalog,prefix);
        if(editor.open(settingsDialog)){
            boolean global=ProfileTheme.confirm(settingsDialog,t("Usar também este morfotipo como padrão no catálogo pessoal ao salvar?","Also use this morphotype as the personal catalog default when saving?"),"SpermTraceJ",theme)==0;
            for(String k:catalog.stringPropertyNames())if(k.startsWith(prefix)){
                projectTaxonomy.setProperty(k,catalog.getProperty(k));
                if(global)catalogHeadUpdates.setProperty(k,catalog.getProperty(k));
                else catalogHeadUpdates.remove(k);
            }
        }
    }
    private void editMetadata(boolean morphology){
        Properties props=loadTaxonomy();props.putAll(projectTaxonomy);
        JDialog dialog=new JDialog(settingsDialog,morphology?t("Morfologia da cabeça espermática","Sperm head morphology"):t("Classificação taxonômica","Taxonomic classification"),Dialog.ModalityType.APPLICATION_MODAL);PluginWindowIcon.apply(dialog);
        JPanel body=new JPanel(new GridBagLayout());body.setBorder(new EmptyBorder(12,14,12,14));body.setBackground(theme.color(0));GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(4,5,4,5);c.fill=GridBagConstraints.HORIZONTAL;
        String[] taxonomyFields={"kingdom","phylum","class","order","family","genus","species","subspecies","scientific.name","common.name","source"};
        String[] taxonomyPt={"Reino","Filo","Classe","Ordem","Família","Gênero","Espécie","Subespécie (opcional)","Nome científico completo","Nome popular (opcional)","Fonte da classificação"};
        String[] taxonomyEn={"Kingdom","Phylum","Class","Order","Family","Genus","Species","Subspecies (optional)","Full scientific name","Common name (optional)","Classification source"};
        JTextField[] fields=new JTextField[taxonomyFields.length];final JTextField[] notes={null};java.util.List<JCheckBox> morphChecks=new ArrayList<JCheckBox>();
        int row=0;
        if(morphology){
            String[] options={"Oval ou elíptica","Alongada","Falciforme ou curvada","Com gancho","Filiforme","Helicoidal","Assimétrica ou complexa","Não determinada"};
            String current=props.getProperty(taxonKey("morphotypes"),defaultTaxonomy("morphotypes"));Set<String> selected=new HashSet<String>();for(String item:current.split(","))selected.add(item.trim());
            JLabel help=theme.secondaryLabel(t("Selecione um ou mais morfotipos da CABEÇA espermática; as categorias podem coexistir.","Select one or more sperm HEAD morphotypes; categories may coexist."),11,false);c.gridx=0;c.gridy=row++;c.gridwidth=2;body.add(help,c);
            JPanel choices=new JPanel(new GridLayout(4,2,4,2));choices.setOpaque(false);for(String option:options){String label=UiText.english?translateMorph(option):option;JCheckBox check=new JCheckBox(label,selected.contains(option));check.setOpaque(false);check.setForeground(theme.color(2));check.setFont(theme.font(11,false));morphChecks.add(check);choices.add(check);}c.gridx=0;c.gridy=row++;c.gridwidth=2;body.add(choices,c);
            c.gridwidth=1;c.gridx=0;c.gridy=row;body.add(theme.label(t("Características adicionais","Additional characteristics"),12,true),c);c.gridx=1;notes[0]=new JTextField(props.getProperty(taxonKey("morphology.notes"),""),24);notes[0].setFont(theme.font(12,false));body.add(notes[0],c);row++;
        }else{
            for(int i=0;i<taxonomyFields.length;i++){c.gridy=row++;c.gridx=0;c.weightx=0;body.add(theme.label(UiText.english?taxonomyEn[i]:taxonomyPt[i],12,true),c);c.gridx=1;c.weightx=1;fields[i]=new JTextField(props.getProperty(taxonKey(taxonomyFields[i]),defaultTaxonomy(taxonomyFields[i])),20);fields[i].setFont(theme.font(12,false));body.add(fields[i],c);}
        }
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setOpaque(false);JButton cancel=theme.action("taxonomy-cancel",t("Cancelar","Cancel"),"lucide/circle-x",false,()->dialog.dispose());JButton save=theme.action("taxonomy-save",t("Salvar","Save"),"lucide/check",true,()->{
            if(morphology){StringBuilder chosen=new StringBuilder();String[] options={"Oval ou elíptica","Alongada","Falciforme ou curvada","Com gancho","Filiforme","Helicoidal","Assimétrica ou complexa","Não determinada"};for(int i=0;i<morphChecks.size();i++)if(morphChecks.get(i).isSelected()){if(chosen.length()>0)chosen.append(", ");chosen.append(options[i]);}props.setProperty(taxonKey("morphotypes"),chosen.toString());props.setProperty(taxonKey("morphology.notes"),notes[0].getText().trim());}
            else for(int i=0;i<taxonomyFields.length;i++)props.setProperty(taxonKey(taxonomyFields[i]),fields[i].getText().trim());
            Properties global=loadTaxonomy();
            for(String field:taxonomyFields){
                String key=taxonKey(field);
                if(props.containsKey(key)){
                    global.setProperty(key,props.getProperty(key));
                    projectTaxonomy.setProperty(key,props.getProperty(key));
                }
            }
            saveTaxonomy(global);dialog.dispose();
        });actions.add(cancel);actions.add(save);c.gridx=0;c.gridy=row;c.gridwidth=2;body.add(actions,c);dialog.setContentPane(body);dialog.getRootPane().setDefaultButton(save);dialog.pack();dialog.setMinimumSize(new Dimension(520,dialog.getHeight()));dialog.setLocationRelativeTo(settingsDialog);dialog.setVisible(true);
    }
    private String translateMorph(String value){return CatalogLabels.display(9,value,UiText.english); }
    java.util.List<String> matches(String query,boolean sp){
        java.util.List<String> result=new ArrayList<>();
        Properties cat=loadTaxonomy();String q=CatalogLabels.fold(sp?query:CatalogLabels.stainKey(query,null));
        if(q.isEmpty())return result;
        for(String n:sp?speciesList:stainList){
            boolean match=q.equals(CatalogLabels.fold(sp?n:CatalogLabels.stainKey(n,null)))||(!id(query).isEmpty()&&id(query).equals(id(n)));
            if(sp){
                String uuid=cat.getProperty("species.uuid."+id(n));
                match|=q.equals(CatalogLabels.fold(cat.getProperty("taxonomy."+uuid+".common.name","")));
                for(String k:cat.stringPropertyNames())if(k.startsWith("species.renamed.")&&q.equals(CatalogLabels.fold(k.substring(16)))&&
                    cat.getProperty("species.technical."+id(n),id(n)).equals(cat.getProperty("species.technical."+id(k.substring(16)),id(k.substring(16)))))match=true;
            }
            if(!sp){
                String prefix="stain."+id(n)+".";
                for(String k:cat.stringPropertyNames())if(k.equals(prefix+"display")||k.equals(prefix+"en")||k.startsWith(prefix+"alias."))
                    match|=q.equals(CatalogLabels.fold(cat.getProperty(k)));
            }
            if(match)result.add(n);
        }
        return result;
    }
    String identityInfo(String n,boolean sp){
        String key=sp?speciesKey(n):id(n);int linked=0,refs=0;boolean active=false;
        for(DetectionProfiles.Profile p:repository.all())if(key.equals(sp?p.species:p.stain)){linked++;active|=repository.isActive(p);}
        try{for(ReferenceStore.Revision r:new ReferenceStore().all())if(n.equals(r.data.getProperty(sp?"species":"stain")))refs++;}
        catch(Exception e){refs=-1;}
        String code=sp?taxonIdentity(n).substring(0,8):key;
        boolean builtin=sp?Arrays.asList(REFERENCE_SPECIES,"Bos taurus","Canis lupus familiaris","Felis catus","Sus scrofa domesticus","Rattus norvegicus").contains(n):n.equals("Rosa Bengala")||n.equals(REFERENCE_STAIN);
        return n+" · "+code+" · "+(builtin?t("interno","built-in"):t("local","local"))+
            t(" · perfis "," · profiles ")+linked+t(" · revisões "," · revisions ")+(refs<0?"?":refs)+
            (active?t(" · padrão local"," · local default"):t(" · disponível"," · available"))+
            (n.equals(sp?editingOriginalSpecies:editingOriginalStain)?t(" · projeto"," · project"):"");
    }
    String chooseIdentity(java.util.List<String> names,boolean sp){
        DefaultListModel<String> items=new DefaultListModel<>();for(String n:names)items.addElement(identityInfo(n,sp));
        JList<String> list=new JList<>(items);list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        if(names.size()==1)list.setSelectedIndex(0);
        list.setVisibleRowCount(Math.min(6,names.size()));
        if(ProfileTheme.choose(catalogOwner,new JScrollPane(list),t("Correspondências no catálogo","Catalog matches"),theme,t("Cancelar","Cancel"),t("Usar existente","Use existing"))!=1||list.getSelectedIndex()<0)return null;
        String v=names.get(list.getSelectedIndex());if(sp)explicitSpecies=v;else explicitStain=v;return v;
    }
    boolean useExisting(String q,boolean sp){
        java.util.List<String> names=matches(q,sp);if(names.isEmpty())return false;
        String v=chooseIdentity(names,sp);if(v!=null)(sp?speciesBox:stainBox).setSelectedItem(v);
        return true;
    }
    void reviewDuplicates(){
        StringBuilder lines=new StringBuilder();
        for(boolean sp:new boolean[]{true,false})for(String n:sp?speciesList:stainList)
            if(matches(n,sp).size()>1)lines.append(identityInfo(n,sp)).append("\n");
        lines.append(lines.length()==0?t("Nenhuma duplicata detectada.","No duplicates found."):
            t("Vínculos locais. Consolidação exige revisão separada e autorização explícita. Nenhum registro será alterado.",
              "Local links. Consolidation requires separate review and explicit authorization. No records will change."));
        JTextArea report=new JTextArea(lines.toString(),8,65);report.setEditable(false);
        JOptionPane.showMessageDialog(catalogOwner,new JScrollPane(report));
    }
    String stainLabelFor(String key){
        Properties cat=loadTaxonomy();String prefix="stain."+id(key)+".";
        String en=cat.getProperty(prefix+"en","");
        return UiText.english&&!en.isEmpty()?en:cat.getProperty(prefix+"display",CatalogLabels.display(7,key,UiText.english));
    }
    void configureCatalogStains(JComboBox<String> box){
        CatalogLabels.configureStains(box);
        box.setRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean on,boolean focus){
                return super.getListCellRendererComponent(l,v==null?"":stainLabelFor(v.toString()),i,on,focus);
            }
        });
        box.setEditor(new javax.swing.plaf.basic.BasicComboBoxEditor(){
            String raw="",display="";
            public void setItem(Object item){raw=Objects.toString(item,"");display=stainLabelFor(raw);super.setItem(display);}
            public Object getItem(){return editor.getText().equals(display)?raw:editor.getText().trim();}
        });
    }
    private String canonicalStain(String query){
        java.util.List<String> found=matches(query,false);
        if(found.size()>1&&found.contains(explicitStain))return explicitStain;
        return found.size()==1?found.get(0):CatalogLabels.stainKey(query,null);
    }
    private String canonicalSpecies(String query){
        java.util.List<String> found=matches(query,true);
        if(found.size()>1&&found.contains(explicitSpecies))return explicitSpecies;
        return found.size()==1?found.get(0):CatalogLabels.spaces(query);
    }
    private String defaultTaxonomy(String f){if("scientific.name".equals(f))return species; if("genus".equals(f)){String[] p=species.split(" ");return p.length>0?p[0]:"";}if("species".equals(f)){String[] p=species.split(" ");return p.length>1?p[1]:"";}if("morphotypes".equals(f)&&REFERENCE_SPECIES.equals(species))return "Oval ou elíptica";return "";}
    private Properties loadTaxonomy(){if(!catalogIssue.isEmpty())return new Properties();File f=catalogFile();if(!Files.notExists(f.toPath()))try{return catalog(Files.readAllBytes(f.toPath()));}catch(Exception ex){throw new IllegalStateException(t("Catálogo ilegível.","Unreadable catalog."),ex);}return new Properties();}
    private void saveTaxonomy(Properties p){if(!catalogIssue.isEmpty())throw new IllegalStateException(catalogIssue);p.setProperty("species",join(speciesList));p.setProperty("stains",join(stainList));Path path=catalogFile().toPath();
        try{
            Files.createDirectories(path.getParent());
            try(java.nio.channels.FileChannel ch=java.nio.channels.FileChannel.open(path.resolveSibling("catalog.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
                java.nio.channels.FileLock lock=ch.lock()){
            byte[] previous=Files.exists(path)?Files.readAllBytes(path):null;
            if(!Arrays.equals(catalogDisk,previous))
                throw new IOException(t("O catálogo mudou. Reabra a janela antes de salvar.","Catalog changed. Reopen settings before saving."));
            Properties earlier=previous==null?null:catalog(previous);
            if(earlier!=null)FileContract.preserveDestination(earlier,p,path.getFileName().toString());
            FileContract.stamp(p);
            Path temp=Files.createTempFile(path.getParent(),"catalog-",".tmp");
            try{try(FileOutputStream out=new FileOutputStream(temp.toFile())){p.store(out,"SpermTraceJ local catalog");out.getFD().sync();}
                byte[] updated=Files.readAllBytes(temp);
                catalog(updated);
                if(earlier!=null&&FileContract.legacy(earlier))FileContract.backupLegacy(path,previous);
                Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);catalogDisk=updated;
            }finally{Files.deleteIfExists(temp);}}
        }catch(IOException ex){throw new IllegalStateException(t("Falha ao salvar catálogo: ","Catalog save failed: ")+ex.getMessage(),ex);}
    }

    class ProfileManager {
        final java.util.List<String> rowKeys=new ArrayList<>();
        final JCheckBox archived=new JCheckBox();final SpermPanel panel;final Window parent;boolean changed;JDialog dialog;JComboBox<DetectionProfiles.Profile> selector;JTable table;DefaultTableModel model;JLabel status;DetectionProfiles.Profile selected;
        ProfileManager(SpermPanel p,Window w){panel=p;parent=w;}
        DetectionProfiles repo(){return repository;}
        boolean directShape;
        void open(){
            dialog=new JDialog(parent,t("Configurar detecção","Configure detection"),Dialog.ModalityType.APPLICATION_MODAL);
            PluginWindowIcon.apply(dialog);dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            dialog.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){if(leave())dialog.dispose();}});
            JTabbedPane sections=view();dialog.setContentPane(sections);styleTree(sections);
            if(directShape){
                DetectionProfiles.Profile exact=repository.find(profileId);
                if(exact==null||exact.archived||exact.version!=profileVersion||!repository.linkable(exact)){
                    MorphologyWindow readOnly=shapeEditor("");
                    JOptionPane.showMessageDialog(parent,readOnly.shapeLabel()+" · "+t("Somente consulta. Restaure o catálogo da versão para editar.","View only. Restore the revision catalog to edit."));
                    dialog.dispose();return;
                }
                select(exact);
                MorphologyWindow w=shapeEditor(shapeDraft);
                if(!w.open(settingsDialog)||w.descriptor().equals(shapeDraft)){dialog.dispose();return;}
                changeShape(w.descriptor());
            }
            GraphicsConfiguration gc=parent.getGraphicsConfiguration();
            Rectangle screen=gc.getBounds();Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);
            int width=screen.width-insets.left-insets.right,height=screen.height-insets.top-insets.bottom;
            dialog.pack();dialog.setMinimumSize(new Dimension(Math.min(730,width),Math.min(380,height)));dialog.setSize(Math.min(width,Math.max(1050,Math.min(dialog.getWidth(),1210))),Math.min(height,Math.max(740,Math.min(dialog.getHeight(),900))));dialog.setLocationRelativeTo(parent);
            int x=screen.x+insets.left,y=screen.y+insets.top;
            dialog.setLocation(Math.max(x,Math.min(dialog.getX(),x+width-dialog.getWidth())),Math.max(y,Math.min(dialog.getY(),y+height-dialog.getHeight())));catalogOwner=dialog;try{dialog.setVisible(true);}finally{catalogOwner=settingsDialog;}
        }
        JTabbedPane view(){SettingsForm root=new SettingsForm();root.setLayout(new BorderLayout(8,8));root.setBorder(new EmptyBorder(12,12,12,12));root.setBackground(panel.color(0));selector=new JComboBox<DetectionProfiles.Profile>(repository.all().stream().filter(p->!p.archived).toArray(DetectionProfiles.Profile[]::new));selector.addActionListener(e->switchSelection());model=new DefaultTableModel(new Object[]{t("Parâmetro","Parameter"),t("Efetivo","Effective"),t("Editar valor próprio","Edit override"),t("Origem","Source"),t("Unidade","Unit"),t("Candidato","Candidate"),t("Herdado","Inherited")},0){private static final long serialVersionUID=1L;public void setValueAt(Object value,final int row,final int col){
                final Object old=getValueAt(row,col);super.setValueAt(value,row,col);
                if(replay||col!=2||Objects.equals(old,value))return;
                edits.addEdit(new javax.swing.undo.AbstractUndoableEdit(){
                    public void undo(){super.undo();model.setValueAt(old,row,col);}
                    public void redo(){super.redo();model.setValueAt(value,row,col);}
                });historyState();preview();
            }
            public boolean isCellEditable(int r,int c){return c==2 && selected!=null&&!selected.archived&&!LegacyProfileGate.matches(selected);}};table=new JTable(model){
                @Override public String getToolTipText(MouseEvent e){
                    int row=rowAtPoint(e.getPoint()),col=columnAtPoint(e.getPoint());return row<0||col<0?null:Objects.toString(getValueAt(row,col),"");
                }
            };table.putClientProperty("terminateEditOnFocusLost",Boolean.TRUE);table.setRowHeight(23);table.setFillsViewportHeight(true);status=panel.secondaryLabel("",12,true);JPanel north=new JPanel(new BorderLayout(6,6));north.setOpaque(false);north.add(selector,BorderLayout.NORTH);archived.setText(t("Arquivados","Archived"));archived.setToolTipText(t("Mostrar arquivados","Show archived"));archived.addActionListener(e->{if(leave())reload(selected);else archived.setSelected(!archived.isSelected());});JPanel choices=new JPanel(new BorderLayout());choices.setOpaque(false);choices.add(archived);
            JPanel group=new JPanel(new FlowLayout(FlowLayout.TRAILING,4,0));group.setOpaque(false);
            group.add(btn("Novo perfil de espécie","New species profile","lucide/folder-plus",()->create("species")));
            group.add(btn("Novo perfil de coloração","New stain profile","lucide/pipette",()->create("stain")));
            group.add(btn("Nova combinação","New combination","lucide/combine",()->create("combined")));
            group.add(named("Histórico","History","lucide/clipboard-list",()->{TransferPanel.history(this);candidates();}));
            more=panel.action("version-menu",t("Mais ações","More actions"),"lucide/chevron-down",false,()->{
                JPopupMenu menu=versionMenu();menu.show(more,0,more.getHeight());
            });
            hint(more,more.getText());more.setPreferredSize(null);group.add(more);
            choices.add(group,BorderLayout.EAST);
            north.add(choices,BorderLayout.CENTER);
            JPanel info=new JPanel(new GridLayout(0,1));info.setOpaque(false);info.add(context);info.add(status);info.add(issues);north.add(info,BorderLayout.SOUTH);
            issues.setFocusable(true);
            issues.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){showIssues();}});
            issues.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,0),"details");
            issues.getActionMap().put("details",new AbstractAction(){public void actionPerformed(ActionEvent e){showIssues();}});
            selector.setRenderer(new DefaultListCellRenderer(){
                public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean on,boolean focus){
                    DetectionProfiles.Profile p=(DetectionProfiles.Profile)v;
                    String label=p==null?t("Selecionar perfil","Select profile"):p.name+" ("+version(p)+") "+stateOf(p);
                    super.getListCellRendererComponent(l,label,i,on,focus);
                    setToolTipText(p==null?null:destinationName(p)+" | "+p.id+" | "+stateOf(p));
                    return this;
                }
            });selector.setPreferredSize(new Dimension(720,32));
            table.getTableHeader().setReorderingAllowed(false);
            int[] widths={251,76,153,154,76,110,84};
            widths[0]=290;for(int i=0;i<widths.length;i++)widths[i]+=Math.max(0,panel.currentFontDelta())*widths[i]/12;
            table.setRowHeight(Math.max(23,19+panel.currentFontDelta()*2));
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            table.addComponentListener(new ComponentAdapter(){
                public void componentResized(ComponentEvent event){resizeColumns();}
            });
            for(int i=0;i<widths.length;i++)table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            root.add(north,BorderLayout.NORTH);
            JPanel body=new JPanel(new BorderLayout(0,5));body.setOpaque(false);root.add(body);
            JPanel sci=new JPanel(new BorderLayout(0,3));sci.setOpaque(false);
            javax.swing.border.TitledBorder border=BorderFactory.createTitledBorder(t("Referência científica","Scientific reference"));
            border.setTitleColor(panel.color(2));border.setTitleFont(panel.font(12,true));sci.setBorder(border);
            JPanel pick=new JPanel(new BorderLayout(5,0));pick.setOpaque(false);
            refs.setRenderer(ScientificReference.renderer());refs.setPreferredSize(new Dimension(475,32));
            refs.setPrototypeDisplayValue(new ReferenceStore.Revision(UUID.randomUUID(),1,new Properties()));
            refs.addActionListener(e->{if(!refreshing)showReference();});pick.add(refs);
            JPanel useRef=new JPanel(new BorderLayout(4,0));useRef.setOpaque(false);
            useRef.add(named("Associar referência","Link reference","lucide/eye",()->transfer(false)),BorderLayout.WEST);
            useRef.add(named("Importar valores selecionados","Import selected values","lucide/download",()->transfer(true)));
            pick.add(useRef,BorderLayout.EAST);sci.add(pick,BorderLayout.NORTH);
            sci.add(card);sci.add(warning,BorderLayout.SOUTH);
            JPanel top=new JPanel(new BorderLayout(0,4));top.setOpaque(false);top.add(sci);
            morphology=panel.action("morphotype-edit",t("Morfotipo","Head shape"),"lucide/shapes",false,()->editShape());
            morphology.setPreferredSize(null);
            JPanel shapeRow=new JPanel(new BorderLayout(9,0));shapeRow.setOpaque(false);
            shapeRow.add(morphology,BorderLayout.WEST);shapeRow.add(support);
            modeBox=new JComboBox<>(new String[]{Guidance.label(0),Guidance.label(1),Guidance.label(2)});
            modeBox.setName("proposal-mode");
            modeBox.getAccessibleContext().setAccessibleName(t("Modo de detecção","Detection mode"));
            modeBox.addActionListener(e->chooseMode());
            shapeRow.add(modeBox,BorderLayout.EAST);top.add(shapeRow,BorderLayout.NORTH);
            JPanel editTools=new JPanel(new FlowLayout(FlowLayout.TRAILING,5,0));editTools.setOpaque(false);
            undoButton=btn("Desfazer edição","Undo edit","lucide/undo-2",()->step(false));
            redoButton=btn("Refazer edição","Redo edit","lucide/redo-2",()->step(true));
            editTools.add(undoButton);editTools.add(redoButton);
            editTools.add(named("Ir ao campo","Go to field","lucide/crosshair",()->focusRow(problemRow)));
            advanced=panel.action("technical-settings",t("Configurações avançadas","Advanced settings"),"lucide/settings-2",false,()->{finishCell();openPanel(!technical);});
            advanced.setPreferredSize(null);hint(advanced,advanced.getText());editTools.add(advanced);
            JPanel heading=new JPanel(new BorderLayout());heading.setOpaque(false);
            heading.add(editTitle);heading.add(editTools,BorderLayout.EAST);
            top.add(heading,BorderLayout.SOUTH);body.add(top,BorderLayout.NORTH);
            table.setPreferredScrollableViewportSize(new Dimension(980,184));
            grid=new JScrollPane(table);grid.setColumnHeaderView(table.getTableHeader());
            grid.getViewport().addComponentListener(new ComponentAdapter(){
                public void componentResized(ComponentEvent event){resizeColumns();}
            });
            pages.add(basic,"limits");pages.add(expert,"technical");body.add(pages);
            basic.add(grid);expert.add(new JLabel(t("Ajustes do detector • confira os valores herdados antes de editar.","Detector settings • check inherited values before editing.")),BorderLayout.NORTH);
            btn("Duplicar","Duplicate","lucide/copy-plus",()->duplicate());
            btn("Definir padrão local, sem alterar o projeto","Set local default without changing project","lucide/rotate-ccw-clock",()->activateSelected());
            btn("Arquivar / recuperar","Archive / recover","lucide/archive",()->manage(false));
            btn("Excluir rascunho","Delete draft","lucide/trash",()->manage(true));
            btn("Desativar padrão local","Deactivate local default","lucide/circle-x",()->deactivateSelected());
            JPanel toolbar=new JPanel(new BorderLayout(0,5));toolbar.setBorder(new EmptyBorder(4,9,8,9));
            JPanel primary=new JPanel(new GridBagLayout());primary.setOpaque(false);
            GridBagConstraints slot=new GridBagConstraints();slot.fill=GridBagConstraints.BOTH;
            slot.weighty=1;slot.weightx=1;slot.insets=new Insets(0,3,0,3);
            primary.add(named("Cancelar","Cancel","lucide/x",()->{if(dialog!=null)dialog.dispose();}),slot);
            primary.add(named("Salvar configuração","Save configuration","lucide/save",()->saveVersion()),slot);
            use=panel.action("profile-circle-check",t("Usar este perfil no projeto","Use this profile in project"),"lucide/circle-check",true,()->confirmUse());
            use.putClientProperty("reportPrimary",Boolean.TRUE);hint(use,t("Confirmar e ativar esta versão no projeto","Confirm and activate this version in the project"));
            use.getAccessibleContext().setAccessibleName(use.getText());commands.put("lucide/circle-check",use);use.setPreferredSize(null);primary.add(use,slot);
            primary.setPreferredSize(new Dimension(655,43));
            toolbar.add(primary);
            reason.setPreferredSize(new Dimension(240,reason.getPreferredSize().height+5));reason.setHorizontalAlignment(SwingConstants.RIGHT);toolbar.add(reason,BorderLayout.NORTH);
            JPanel flow=new JPanel(new BorderLayout());flow.setOpaque(false);
            flow.add(new JScrollPane(root));JScrollPane footer=new JScrollPane(toolbar,JScrollPane.VERTICAL_SCROLLBAR_NEVER,JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
            footer.setBorder(null);footer.setPreferredSize(new Dimension(200,toolbar.getPreferredSize().height+22));flow.add(footer,BorderLayout.SOUTH);
            locate();loadSelected();JTabbedPane sections=new JTabbedPane();
            sections.addTab(t("Configurar detecção","Configure detection"),flow);
            sections.addTab(t("Biblioteca de referências","Reference library"),new JScrollPane(new ReferenceEditor(panel,dialog,speciesList,stainList).pane));
            sections.addChangeListener(e->{if(sections.getSelectedIndex()==0)refreshRefs();});
            sections.setUI(new ReportSelectors.Sections(panel));ReportSelectors.watchFocus(sections);
            for(int i=0;i<sections.getTabCount();i++)sections.setTabComponentAt(i,panel.label(sections.getTitleAt(i),13,true));
            ProfileTheme.tree(sections,panel);return sections;
        }
        JButton advanced,more;
        boolean technical;
        final JLabel reason=new JLabel(" "),editTitle=new JLabel();
        final JPanel pages=new JPanel(new CardLayout()),basic=new JPanel(new BorderLayout()),expert=new JPanel(new BorderLayout());
        JScrollPane grid;
        void resizeColumns(){
            if(grid==null)return;
            int width=grid.getViewport().getExtentSize().width;
            int mode=width<904+Math.max(0,panel.currentFontDelta())*75?JTable.AUTO_RESIZE_OFF:JTable.AUTO_RESIZE_ALL_COLUMNS;
            if(table.getAutoResizeMode()!=mode)table.setAutoResizeMode(mode);
        }
        JPopupMenu versionMenu(){
            JPopupMenu menu=new JPopupMenu();
            JLabel target=new JLabel(selected==null?t("Sem seleção","No selection"):selected.name+" · "+version(selected));
            target.setBorder(new EmptyBorder(7,10,7,10));menu.add(target);menu.addSeparator();
            for(String key:new String[]{"copy-plus","archive","trash","rotate-ccw-clock","circle-x"}){
                if(key.equals("rotate-ccw-clock"))menu.addSeparator();
                JButton cmd=commands.get("lucide/"+key);
                String title=key.equals("copy-plus")?t("Duplicar","Duplicate"):cmd.getToolTipText();
                if(key.equals("archive"))title=selected!=null&&selected.archived?t("Recuperar","Recover"):t("Arquivar","Archive");
                JMenuItem item=new JMenuItem(title,key.equals("copy-plus")||key.equals("archive")?null:cmd.getIcon());item.setEnabled(cmd.isEnabled());
                item.setToolTipText(title+" · "+target.getText());item.getAccessibleContext().setAccessibleName(item.getToolTipText());
                item.addActionListener(e->cmd.doClick(0));item.setForeground(panel.color(2));item.setBackground(panel.token("panel"));menu.add(item);
            }
            menu.setBackground(panel.token("panel"));ProfileTheme.tree(menu,panel);return menu;
        }
        void openPanel(boolean show){
            technical=show;
            (technical?expert:basic).add(grid,BorderLayout.CENTER);
            ((CardLayout)pages.getLayout()).show(pages,technical?"technical":"limits");
            label(advanced,technical?t("Voltar aos limites","Back to limits"):t("Configurações avançadas","Advanced settings"));
            advanced.setIcon(new PanelIcon(technical?"lucide/chevron-left":"lucide/settings-2"));
            editTitle.setText(technical?t("Ajustes técnicos","Technical settings"):guideDraft.isEmpty()?t("Limites dimensionais","Dimensional limits"):t("Limites opcionais","Optional limits"));
            editTitle.setToolTipText(technical||!guideDraft.isEmpty()?editTitle.getText():t("A detecção exige os dois mínimos pós-resfriamento.","Detection requires both post-cooling minima."));filterRows();pages.revalidate();pages.repaint();
        }
        final JComboBox<ReferenceStore.Revision> refs=new JComboBox<>();
        final ScientificReference card=new ScientificReference();
        final JLabel warning=new JLabel(" ");
        boolean refreshing;String refError="",lastViewed="";
        JButton use;
        JButton named(String pt,String en,String icon,Runnable task){
            JButton b=btn(pt,en,icon,task);b.setPreferredSize(null);b.setText(t(pt,en));return b;
        }
        String stainName(String key){
            for(String n:stainList)if(id(n).equals(key))return stainLabelFor(n);
            return key;
        }
        String destinationName(DetectionProfiles.Profile p){
            String n=p.species;for(String item:speciesList)if(speciesKey(item).equals(p.species)){n=item;break;}
            return "stain".equals(p.kind)?stainName(p.stain):"species".equals(p.kind)?n:n+" × "+stainName(p.stain);
        }
        String version(DetectionProfiles.Profile p){
            return p==null?t("Nenhum","None"):"v"+p.version+(p.id.startsWith("custom.")?" · "+p.id.substring(7,15):t(" interna"," built-in"));
        }
        String versionOfProject(){return repository.find(profileId)==null?"v"+profileVersion:version(repository.find(profileId));}
        String originName(String key){
            DetectionProfiles.Profile p=repository.find(key);
            if(p==null)return key;
            if(p==selected)return t("Próprio","Own");
            return ("species".equals(p.kind)?t("Espécie","Species"):t("Coloração","Stain"))+" · v"+p.version;
        }
        void filterRows(){
            TableRowSorter<DefaultTableModel> sorter=new TableRowSorter<>(model);
            for(int i=0;i<model.getColumnCount();i++)sorter.setSortable(i,false);
            sorter.setRowFilter(new RowFilter<DefaultTableModel,Integer>(){
                public boolean include(Entry<? extends DefaultTableModel,? extends Integer> e){
                    return technical!=Arrays.asList(DetectionProfiles.DIMENSIONS).contains(rowKeys.get(e.getIdentifier()));
                }
            });
            table.setRowSorter(sorter);
        }
        JButton morphology;
        final JLabel support=new JLabel(" ");
        String shapeInitial="",shapeDraft="";
        String stateOf(DetectionProfiles.Profile p){
            boolean used=p.id.equals(profileId)&&profileVersion==p.version&&verifiable(profileSnapshot);
            String label=used?t("Em uso","In use"):p.archived?t("Arquivado","Archived"):
                DetectionProfiles.builtin(p)?t("Modelo interno","Built-in template"):"";
            return repository.isActive(p)?(label.isEmpty()?t("Padrão local","Local default"):label+t(", padrão local",", local default")):label;
        }
        boolean targetCombination(){
            return selected!=null&&"combined".equals(selected.kind)&&selected.species.equals(speciesKey(species))&&selected.stain.equals(id(stain));
        }
        MorphologyWindow shapeEditor(String value){
            Properties props=loadTaxonomy();props.putAll(projectTaxonomy);
            MorphologyWindow editor=new MorphologyWindow(panel,SpeciesSettings.this,props,taxonKey("head."));
            if(!value.isEmpty())editor.restore(value);
            editor.profileDraft=true;return editor;
        }
        HeadGeometry currentStrategy(){
            return MorphologyWindow.valid(shapeDraft)?shapeEditor(shapeDraft).strategy():HeadGeometry.MANUAL;
        }
        String shapeSummary(){
            if(!MorphologyWindow.valid(shapeDraft))return t("Não determinada","Undetermined");
            MorphologyWindow w=shapeEditor(shapeDraft);
            return w.shapeLabel()+" · "+w.strategy().label(UiText.english);
        }
        boolean calibratedImage(){
            ij.ImagePlus image=ij.WindowManager.getCurrentImage();
            if(image==null)image=panel.app.active;
            if(image==null||!panel.app.calibrated(image))return false;
            double scale=panel.app.calibrationFor(image).scale;
            return Double.isFinite(scale)&&scale>0;
        }
        JComboBox<String> modeBox;
        String guideDraft="";
        boolean picking;
        void resetMode(){
            picking=true;
            try{
                modeBox.setEnabled(targetCombination()&&!selected.archived&&!LegacyProfileGate.matches(selected));
                modeBox.setSelectedIndex(Guidance.mode(guideDraft));
                modeBox.setToolTipText(Guidance.summary(guideDraft,true));
            }catch(Exception e){modeBox.setSelectedIndex(-1);modeBox.setEnabled(false);}
            finally{picking=false;}
        }
        Properties prior(ReferenceStore.Revision r){
            for(String raw:new String[]{guideDraft,selected.guidance})if(!raw.isEmpty()){
                Properties e=Guidance.read(raw);
                if(Guidance.same(e,r,selected.stain))return e;
            }
            for(Properties e:repository.trail.events.values())if(selected.id.equals(e.getProperty("after"))&&
                !repository.trail.revoked(e.getProperty("event"))&&Guidance.same(e,r,selected.stain))return e;
            return null;
        }
        String askTransfer(ReferenceStore.Revision r){
            JTextField note=new JTextField(32);
            Object[] body={"<html><body width='360'>"+Guidance.warning()+"</body></html>",
                r.data.getProperty("stain")+" → "+stainName(selected.stain),t("Observação opcional","Optional note"),note};
            return ProfileTheme.choose(dialog,body,t("Usar referência","Use reference"),panel,
                t("Usar referência","Use reference"),t("Cancelar","Cancel"))==0?note.getText():null;
        }
        void chooseMode(){
            if(picking||modeBox==null||!modeBox.isEnabled())return;
            int choice=modeBox.getSelectedIndex();
            try{
                ReferenceStore.Revision r=reference();
                String why="";boolean cross=false;Properties previous=null;
                if(choice==1){
                    if(r==null||ambiguous(r))throw new IllegalArgumentException(t("Selecione primeiro uma referência da mesma espécie.","First select a reference for this species."));
                    if(!ProfileTrail.stain(r.data.getProperty("stain","")).equals(selected.stain)){
                        cross=true;previous=prior(r);
                        why=previous==null?askTransfer(r):previous.getProperty("why","");
                        if(why==null)return;
                    }
                }
                String next=Guidance.create(choice,repository,selected,r,why,cross);
                if(previous!=null){
                    Properties q=Guidance.read(next);
                    if(previous.containsKey("ack.origin"))q.setProperty("ack.origin",previous.getProperty("ack.origin"));
                    if(previous.containsKey("ack.utc"))q.setProperty("ack.utc",previous.getProperty("ack.utc"));
                    else q.setProperty("ack.origin","legacy-justification");
                    next=Guidance.seal(q);
                }
                if(choice==1&&!guideDraft.isEmpty()){
                    Properties old=Guidance.read(guideDraft);
                    if(Guidance.MEAN.equals(old.getProperty("algorithm"))&&ProfileTrail.key(r).equals(old.getProperty("reference"))
                        &&r.data.getProperty("integrity.sha256").equals(old.getProperty("sha"))&&selected.stain.equals(old.getProperty("target")))return;
                }
                if(!cross&&choice!=0&&ProfileTheme.confirm(dialog,Guidance.summary(next,true)+"\n"+
                    t("Proposta para revisão. Sem validação científica. Salve e confirme a versão.","Review required. Not scientifically validated. Save and confirm revision."),
                    t("Modo de detecção","Detection mode"),panel)!=0)return;
                guideDraft=next;openPanel(technical);candidates();preview();
            }catch(Exception e){ProfileTheme.choose(dialog,e.getMessage(),t("Configurar detecção","Configure detection"),panel,t("Fechar","Close"));}
            finally{resetMode();}
        }
        void resetShape(){
            guideDraft=selected==null?"":selected.guidance;resetMode();
            shapeInitial=shapeDraft=selected==null?"":selected.morphology;
            if(targetCombination())shapeInitial=shapeDraft=selected.morphology.isEmpty()?shapeEditor("").descriptor():selected.morphology;
            morphology.setEnabled(targetCombination()&&!selected.archived&&!LegacyProfileGate.matches(selected)&&MorphologyWindow.valid(shapeDraft));
            paintShape();
        }
        void paintShape(){
            if(!targetCombination()||!MorphologyWindow.valid(shapeDraft)){
                label(morphology,t("Morfotipo","Head shape"));morphology.setIcon(new PanelIcon("lucide/shapes"));
                support.setText(t("Selecione a combinação do projeto.","Select the project combination."));return;
            }
            MorphologyWindow w=shapeEditor(shapeDraft);Icon icon=w.shapeIcon();
            morphology.setIcon(icon==null?new PanelIcon("lucide/shapes"):icon);
            label(morphology,t("Morfotipo · ","Head shape · ")+w.shapeLabel());
            hint(morphology,t("Editar morfotipo da cabeça","Edit head morphology")+" · "+w.shapeLabel());
            support.setText(w.strategy()==HeadGeometry.MANUAL?t("Delimitação manual • sem estratégia específica","Manual tracing • no specific strategy"):
                w.strategy().label(UiText.english)+t(" · Sem validação científica"," · Not scientifically validated"));
            support.setToolTipText(support.getText());
        }
        void editShape(){
            finishCell();MorphologyWindow w=shapeEditor(shapeDraft);
            if(w.open(dialog))changeShape(w.descriptor());
        }
        void changeShape(String next){
            if(!morphology.isEnabled()||!MorphologyWindow.valid(next))throw new IllegalArgumentException(t("Morfotipo inválido.","Invalid morphology."));
            final String before=shapeDraft;
            if(before.equals(next))return;
            shapeDraft=next;paintShape();
            edits.addEdit(new javax.swing.undo.AbstractUndoableEdit(){
                public void undo(){super.undo();shapeDraft=before;paintShape();}
                public void redo(){super.redo();shapeDraft=next;paintShape();}
            });historyState();preview();
        }
        boolean associatedWith(ReferenceStore.Revision r){
            if(selected==null||r==null)return false;
            for(Properties e:repository.trail.events.values())if(selected.id.equals(e.getProperty("after"))&&
                "review".equals(e.getProperty("action"))&&"profile".equals(e.getProperty("link.scope"))&&
                ProfileTrail.key(r).equals(e.getProperty("reference"))&&!repository.trail.revoked(e.getProperty("event")))return true;
            return false;
        }
        String linkedReference(){
            if(selected==null)return "";
            String result="";int count=0;
            for(Properties e:repository.trail.events.values()){
                if(!selected.id.equals(e.getProperty("after"))||!"review".equals(e.getProperty("action"))||
                    !"profile".equals(e.getProperty("link.scope"))||repository.trail.revoked(e.getProperty("event")))continue;
                result=e.getProperty("reference");count++;
            }
            return count==1?result:"";
        }
        void associate(ReferenceStore.Revision r,String why)throws IOException{associate(r,why,false);}
        void associate(ReferenceStore.Revision r,String why,boolean confirmed)throws IOException{
            if(selected==null||r==null||ambiguous(r)||!TransferPanel.eligibleSource(r,selected)||associatedWith(r))throw new IllegalArgumentException(t("Confira a origem.","Check source."));
            new ReferenceStore().requireCurrent(r);
            Properties event=ProfileTrail.proposal(repository,selected,r,why,null,null,0,confirmed);
            event.setProperty("link.scope","profile");
            repository.record(selected,event);
        }
        ReferenceStore.Revision reference(){return (ReferenceStore.Revision)refs.getSelectedItem();}
        boolean ambiguous(ReferenceStore.Revision r){
            return matches(r.data.getProperty("stain",""),false).size()>1||matches(r.data.getProperty("species",""),true).size()>1;
        }
        void refreshRefs(){
            refreshing=true;refError="";refs.removeAllItems();refs.addItem(null);
            try{
                String sid=selected==null||selected.species.isEmpty()?speciesKey(species):selected.species;
                ReferenceStore library=new ReferenceStore();
                java.util.List<ReferenceStore.Revision> choices=library.current();
                String linked=linkedReference();
                if(!guideDraft.isEmpty()&&Guidance.mode(guideDraft)==1)linked=Guidance.read(guideDraft).getProperty("reference");
                if(!linked.isEmpty()&&!selected.id.equals(lastViewed))rememberReference=linked;
                lastViewed=selected==null?"":selected.id;
                String desired=rememberReference;
                for(ReferenceStore.Revision old:library.all()){
                    String key=ProfileTrail.key(old);
                    if((key.equals(desired)||associatedWith(old))&&choices.stream().noneMatch(x->ProfileTrail.key(x).equals(key)))choices.add(old);
                }
                for(ReferenceStore.Revision r:choices)if(sameTaxon(r.data.getProperty("species"),sid)){
                    refs.addItem(r);if(ProfileTrail.key(r).equals(desired))refs.setSelectedItem(r);
                }
            }catch(Exception ex){refs.removeAllItems();refError=ex.getMessage();}
            finally{showReference();refreshing=false;}
        }
        void showReference(){
            ReferenceStore.Revision r=reference();
            if(!refreshing)rememberReference=r==null?"":ProfileTrail.key(r);
            card.display(r);card.setVisible(r!=null);
            refs.setToolTipText(ScientificReference.label(r));candidates();
        }
        void candidates(){
            ReferenceStore.Revision r=reference();
            boolean valid=r!=null&&selected!=null&&"combined".equals(selected.kind)&&!selected.archived&&
                !LegacyProfileGate.matches(selected)&&repository.dependencies(selected).isEmpty()&&TransferPanel.eligibleSource(r,selected)&&!ambiguous(r);
            boolean eligible=false;
            for(int i=0;i<rowKeys.size();i++){
                String key=rowKeys.get(i);String value="—";
                if(valid&&Arrays.asList(DetectionProfiles.DIMENSIONS).contains(key)&&ProfileTrail.reason(r,key).isEmpty()){
                    value=r.data.getProperty(ProfileTrail.refKey(key));eligible=true;
                }
                model.setValueAt(value,i,5);
            }
            boolean associated=valid&&associatedWith(r);
            boolean guided=valid&&!guideDraft.isEmpty()&&Guidance.valid(guideDraft,selected.species,selected.stain)&&ProfileTrail.key(r).equals(Guidance.read(guideDraft).getProperty("reference"));
            JButton link=commands.get("lucide/eye");
            label(link,guided?t("Fonte das médias","Means source"):associated?t("Referência associada","Reference linked"):t("Associar referência","Link reference"));
            commands.get("lucide/download").setEnabled(eligible);link.setEnabled(valid&&!associated&&!guided);
            if(associated)hint(link,t("Associação registrada nesta versão","Link recorded for this revision"));
            boolean extremes=false;
            if(r!=null)for(String key:DetectionProfiles.DIMENSIONS)if(r.data.containsKey(ProfileTrail.refKey(key)))extremes=true;
            String msg=r==null?t("Preencha os valores próprios ou selecione uma referência da mesma espécie.","Enter overrides or select a reference for this species."):
                !valid?t("Verifique a combinação, a espécie e a identificação da coloração.","Check the combination, species and stain identity."):
                !extremes?t("Sem mínimos ou máximos observados. Médias e desvios não definem limites.","No observed minima or maxima. Means and SDs do not define limits."):
                !eligible?t("Sem extremos elegíveis. Confira fase, fonte, método e unidade.","No eligible extremes. Check phase, source, method and unit."):
                t("Extremos observados sujeitos a revisão. Médias não definem limites.","Review observed extremes. Means do not define limits.");
            if(valid&&!selected.stain.equals(ProfileTrail.stain(r.data.getProperty("stain"))))
                msg=r.data.getProperty("stain")+" → "+stainName(selected.stain)+(associated?t(" • Associação registrada. "," • Link recorded. "):t(" • Confira a origem. "," • Check source. "))+msg;
            if(associated&&!msg.contains("→"))msg=t("Associação registrada nesta versão. ","Link recorded for this revision. ")+msg;
            if(guided)msg=t("Médias fixadas nesta configuração. Os desvios e extremos não orientam a proposta.","Means pinned to this configuration. Deviations and extremes do not guide the proposal.")+" "+r.data.getProperty("stain")+" → "+stainName(selected.stain);
            if(guided&&Guidance.OLD.equals(Guidance.read(guideDraft).getProperty("algorithm")))
                msg=t("Versão anterior (mean-v1). Para testar mean-v2, selecione Assistida por médias novamente, salve e use a revisão.",
                      "Earlier version (mean-v1). To try mean-v2, reselect Mean-guided, save and use the revision.");
            if(!refError.isEmpty())msg=refError;
            warning.setText("<html>"+escapeHtml(msg).replace(" • ","<br>")+"</html>");warning.setToolTipText(msg);
        }
        boolean inProject(){
            return selected!=null&&selected.id.equals(profileId)&&selected.version==profileVersion&&
                parameters.v.equals(repository.effective(selected).v)&&verifiable(profileSnapshot);
        }
        String blockUse(){
            if(selected==null||!"combined".equals(selected.kind)||!speciesKey(species).equals(selected.species)||!id(stain).equals(selected.stain))
                return t("Escolha a combinação do projeto.","Choose the project combination.");
            if(selected.archived||LegacyProfileGate.matches(selected))return t("Versão protegida ou arquivada.","Protected or archived revision.");
            if(repository.find(selected.id)!=selected||!repository.currentDisk())return t("Catálogo alterado. Reabra a configuração.","Catalog changed. Reopen setup.");
            if(!repository.dependencies(selected).isEmpty())return t("Dependência inválida. Confira as pendências.","Invalid dependency. Check requirements.");
            if(!dirty()&&!repository.linkable(selected))return repository.stored(selected)?
                t("Revise os valores e a integridade da versão.","Review values and revision integrity."):
                t("Selecione uma versão salva ou crie uma combinação.","Select a saved revision or create a combination.");
            if(dirty()){
                DetectionProfiles.Profile d=selected.copy();d.values.clear();d.values.putAll(values());
                if(!DetectionProfiles.invalid(repository.effective(d).v).isEmpty())return t("Corrija os limites inválidos.","Correct invalid limits.");
            }
            if(!speciesList.contains(species)||!stainList.contains(stain)||ProfileTrail.unknownStain(stain)
                ||matches(species,true).size()>1&&!species.equals(explicitSpecies)||matches(stain,false).size()>1&&!stain.equals(explicitStain)
                ||speciesList.stream().filter(n->speciesKey(n).equals(selected.species)).count()!=1
                ||stainList.stream().filter(n->id(n).equals(selected.stain)).count()!=1)
                return t("Confirme a identidade no catálogo.","Confirm catalog identity.");
            try{repository.trail.verify(repository);}catch(Exception ex){return t("Confira as revisões de origem.","Check source revisions.");}
            if(!dirty()&&inProject())return t("Versão já vinculada.","Already linked.");
            return "";
        }
        void bind(boolean confirmed){
            if(!confirmed)return;
            finishCell();if(dirty())throw new IllegalStateException(t("Salve antes de vincular.","Save before linking."));String problem=blockUse();if(!problem.isEmpty())throw new IllegalStateException(problem);
            DetectionProfiles.Parameters fixed=repository.effective(selected);
            if(!selected.guidance.isEmpty()&&!AssistedEdge.technical(fixed))throw new IllegalArgumentException(Guidance.invalid());
            fixed.guidance=Guidance.pin(repository,selected.guidance,selected,fixed,currentStrategy(),phaseControls.projectId());
            String snapshot=fixed.snapshot();
            if(!verifiable(snapshot)||!DetectionProfiles.invalid(fixed.v).isEmpty())throw new IllegalArgumentException(t("Revise os limites.","Review limits."));
            saveCatalog(true);repository.protectProjectUse(selected);
            profileUse=java.time.Instant.now().toString()+" "+phaseControls.projectId();
            profileId=selected.id;profileVersion=selected.version;profileStatus=selected.status;
            speciesProfileId=DetectionProfiles.NONE.equals(selected.speciesProfileId)?"":selected.speciesProfileId;
            stainProfileId=DetectionProfiles.NONE.equals(selected.stainProfileId)?"":selected.stainProfileId;
            parameters=fixed;profileSnapshot=snapshot;
            if(!selected.morphology.isEmpty()){
                MorphologyWindow saved=shapeEditor(selected.morphology);saved.save();
                for(String k:saved.catalog.stringPropertyNames())if(k.startsWith(saved.prefix))projectTaxonomy.setProperty(k,saved.catalog.getProperty(k));
            }
            editingOriginalSpecies=species;editingOriginalStain=stain;editingOriginalProfile=profileId;
            accepted=true;
        }
        String confirmationText(){
                StringBuilder msg=new StringBuilder(targetText()+" · "+selected.name+" · "+version(selected)+"\n"+
                    t("Fase do projeto • ","Project phase • ")+MeasurementPhase.label(phaseControls.projectId())+"\n");
                if(phaseControls.override()!=null)msg.append(t("Imagem • ","Image • ")+MeasurementPhase.label(phaseControls.override())+"\n");
                Map<String,Double> limits=repository.effective(selected).v;
                msg.append(t("Morfotipo • ","Head shape • ")+shapeSummary()+"\n");
                msg.append(Guidance.summary(selected.guidance,true)).append("\n");
                msg.append(currentStrategy()==HeadGeometry.MANUAL?manualNotice():!selected.guidance.isEmpty()?t("Calibre a imagem e revise a proposta.","Calibrate the image and review the proposal."):DetectionProfiles.completeDimensions(limits)?t("Limites completos. A detecção exige calibração válida.","Complete limits. Detection requires valid calibration."):manualNotice()).append("\n");
                if(selected.guidance.isEmpty())for(String k:DetectionProfiles.DIMENSIONS)msg.append(ParameterLabels.label(k)+"   "+Objects.toString(limits.get(k),t("Pendente","Missing"))+"\n");
                msg.append(t("Confirma também os dados do projeto. Salve o projeto para conservar a seleção.","Also applies project data. Save the project to keep this choice."));
                return msg.toString();
        }
        void confirmUse(){
            try{
                finishCell();String reason=blockUse();if(!reason.isEmpty())throw new IllegalStateException(reason);
                if(dirty()){
                    int choice=ProfileTheme.choose(dialog,t("Há alterações pendentes. O vínculo exige uma versão salva.","Unsaved edits require a saved revision before linking."),use.getText(),panel,
                        t("Voltar à edição","Back to editing"),t("Salvar e usar","Save and use"),t("Cancelar","Cancel"));
                    if(choice!=1||!saveVersion())return;
                    reason=blockUse();if(!reason.isEmpty())throw new IllegalStateException(reason);
                }
                String msg=confirmationText();
                if(ProfileTheme.choose(dialog,msg,use.getText(),panel,t("Cancelar","Cancel"),t("Confirmar","Confirm"))!=1)return;
                bind(true);dialog.dispose();settingsDialog.dispose();
            }catch(Exception e){ProfileTheme.choose(dialog,e.getMessage(),t("Configurar detecção","Configure detection"),panel,t("Fechar","Close"));}
        }
        String targetText(){
            if(speciesBox==null||stainBox==null)return "";
            return species+" × "+stainLabelFor(stain);
        }
        JButton btn(String pt,String en,String icon,Runnable run){
            JButton b=panel.icon("profile-"+icon.substring(7),pt,en,icon,()->{
                try{
                    // Only navigation or destructive commands may discard a draft.
                    boolean inPlace=Arrays.asList("lucide/save","lucide/undo-2","lucide/redo-2","lucide/pencil",
                        "lucide/crosshair","lucide/eye","lucide/download","lucide/clipboard-list").contains(icon);
                    if(inPlace||leave())run.run();
                }catch(RuntimeException ex){ProfileTheme.choose(dialog,ex.getMessage(),t("Configurar detecção","Configure detection"),panel,t("Fechar","Close"));}
            });
            commands.put(icon,b);b.setPreferredSize(new Dimension(36,34));
            return b;
        }
        JButton undoButton,redoButton;
        final Map<String,JButton> commands=new HashMap<>();
        void updateCommands(){
            boolean present=selected!=null;
            boolean editable=present&&!selected.archived&&!LegacyProfileGate.matches(selected);
            boolean combined=editable&&"combined".equals(selected.kind)&&repository.dependencies(selected).isEmpty();
            use.setEnabled(false);reason.setText(t("Selecione uma versão salva.","Select a saved revision."));
            more.setEnabled(present);commands.get("lucide/clipboard-list").setEnabled(present);
            commands.get("lucide/crosshair").setEnabled(editable);
            commands.get("lucide/eye").setEnabled(combined&&reference()!=null);
            commands.get("lucide/download").setEnabled(false);
            commands.get("lucide/copy-plus").setEnabled(present&&!LegacyProfileGate.matches(selected)&&repository.dependencies(selected).isEmpty());
            commands.get("lucide/save").setEnabled(present&&!selected.archived&&!LegacyProfileGate.matches(selected));
            commands.get("lucide/rotate-ccw-clock").setEnabled(present&&repository.ready(selected)&&!selected.archived&&!LegacyProfileGate.matches(selected));
            commands.get("lucide/circle-x").setEnabled(present&&repository.isActive(selected));
            commands.get("lucide/archive").setEnabled(present&&!DetectionProfiles.builtin(selected)&&!LegacyProfileGate.matches(selected)&&!repository.isActive(selected));
            JButton trash=commands.get("lucide/trash");
            String deletion=present&&repository.familyIds(selected).size()>1?t("Excluir conjunto de rascunhos","Delete draft family"):t("Excluir rascunho","Delete draft");
            trash.setToolTipText(deletion);trash.getAccessibleContext().setAccessibleName(deletion);
            trash.setEnabled(present&&selected.neverActivated&&!DetectionProfiles.builtin(selected)&&!repository.isActive(selected));
        }
        final javax.swing.undo.UndoManager edits=new javax.swing.undo.UndoManager();
        boolean replay;
        void historyState(){if(undoButton!=null){undoButton.setEnabled(edits.canUndo());redoButton.setEnabled(edits.canRedo());}}
        void step(boolean redo){
            if(table.isEditing()&&!table.getCellEditor().stopCellEditing())return;
            replay=true;try{if(redo && edits.canRedo())edits.redo();else if(!redo && edits.canUndo())edits.undo();}
            finally{replay=false;historyState();preview();}
        }
        void loadSelected(){if(selector==null||model==null)return;if(table.isEditing())table.getCellEditor().cancelCellEditing();
            pending.clear();edits.discardAllEdits();historyState();selected=(DetectionProfiles.Profile)selector.getSelectedItem();
            resetShape();selector.setToolTipText(selected==null?null:destinationName(selected)+" | "+selected.id+" | "+stateOf(selected));table.setRowSorter(null);model.setRowCount(0);rowKeys.clear();updateCommands();refreshRefs();if(selected==null){openPanel(false);issues.setToolTipText(null);context.setText(targetText()+" · "+t("Nenhum perfil combinado cadastrado","No combined profile registered"));status.setText(repository.trail.problem.isEmpty()?" ":repository.trail.problem);issues.setText(t("Use Nova combinação ou selecione um perfil.","Create a combination or select a profile."));return;}Map<String,Double> effective=new LinkedHashMap<>(DetectionProfiles.Parameters.defaultValues());
            if("combined".equals(selected.kind))effective=repository.effective(selected).v;else effective.putAll(selected.values);
            rowKeys.clear();if(!"stain".equals(selected.kind))rowKeys.addAll(Arrays.asList(DetectionProfiles.DIMENSIONS));
            for(String k:effective.keySet())if(!rowKeys.contains(k))rowKeys.add(k);
            for(String k:rowKeys)model.addRow(new Object[]{ParameterLabels.label(k),effective.get(k),selected.values.get(k),repository.origin(selected,k),ProfileTrail.unit(k)});
            openPanel("stain".equals(selected.kind));preview();
        }
        void reload(DetectionProfiles.Profile target){
            changing=true;selector.removeAllItems();for(DetectionProfiles.Profile item:repository.all())if(!item.archived||archived.isSelected())selector.addItem(item);
            if(target!=null&&(!target.archived||archived.isSelected()))selector.setSelectedItem(target);changing=false;loadSelected();
        }
        void manage(boolean delete){
            if(selected==null||LegacyProfileGate.matches(selected))return;
            if(delete){
                java.util.List<String> ids=repository.familyIds(selected);
                repository.checkDraftFamily(selected,ids,this::referencedBySession,panel.app.projectFile);
                String title=ids.size()>1?t("Excluir conjunto de rascunhos","Delete draft family"):t("Excluir rascunho","Delete draft");
                StringBuilder records=new StringBuilder();
                for(String id:ids)records.append(repository.find(id).name).append(" · ").append(id).append("\n");
                JTextArea list=new JTextArea(records.toString(),Math.min(9,ids.size()+1),45);
                list.setEditable(false);list.setCaretPosition(0);
                JPanel body=new JPanel(new BorderLayout(6,6));
                body.add(new JLabel(t("Excluir definitivamente os registros abaixo?","Permanently delete the following records?")),BorderLayout.NORTH);
                body.add(new JScrollPane(list),BorderLayout.CENTER);
                body.add(new JLabel(t("Se o cadastro foi usado em outro computador, escolha Cancelar.","If the catalog was used on another computer, choose Cancel.")),BorderLayout.SOUTH);
                if(ProfileTheme.choose(dialog,body,title,theme,t("Cancelar","Cancel"),title)!=1)return;
                repository.deleteDraftFamily(selected,ids,this::referencedBySession,panel.app.projectFile);
                reload(null);return;
            }
            String msg=selected.archived?t("Recuperar este perfil?","Recover this profile?"):t("Arquivar este perfil e preservar seu histórico?","Archive this profile and retain its history?");
            if(ProfileTheme.confirm(dialog,msg+" "+selected.id,"SpermTraceJ",theme)!=0)return;
            repository.archive(selected,!selected.archived);reload(null);
        }
        boolean referencedBySession(String id){
            Sperm_Morphometry app=panel.app;
            if(id.equals(app.speciesSettings.profileId)||id.equals(app.speciesSettings.speciesProfileId)||id.equals(app.speciesSettings.stainProfileId))return true;
            for(java.util.List<Sperm_Morphometry.Entry> entries:app.entries.values())
                for(Sperm_Morphometry.Entry cell:entries)if(id.equals(cell.detectionProfileId))return true;
            for(Sperm_Morphometry.Job job:app.jobs)for(Sperm_Morphometry.Entry cell:job.savedEntries)
                if(id.equals(cell.detectionProfileId))return true;
            return false;
        }
        String statusText(String s){return DetectionProfiles.VALIDATED.equals(s)?t("Validado","Validated"):t("Em desenvolvimento","In development");}
        void select(DetectionProfiles.Profile p){if(p==null)return;changing=true;if(((DefaultComboBoxModel)selector.getModel()).getIndexOf(p)<0)selector.addItem(p);selector.setSelectedItem(p);changing=false;loadSelected();}
        void create(String kind){destination(kind,null);}
        void duplicate(){if(selected!=null&&!LegacyProfileGate.matches(selected))destination(selected.kind,selected);}
        void destination(String kind,DetectionProfiles.Profile source){
            JComboBox<String> sp=new JComboBox<>(speciesList.toArray(new String[0])),st=new JComboBox<>(stainList.toArray(new String[0]));
            String sid=species,dye=stain;
            sp.setSelectedItem(speciesList.contains(sid)?sid:null);st.setSelectedItem(stainList.contains(dye)?dye:null);configureCatalogStains(st);
            JTextField name=new JTextField("combined".equals(kind)?targetText():"",26);JPanel fields=new JPanel(new GridLayout(0,1,4,4));
            fields.add(new JLabel(source==null?t("Novo rascunho sem parâmetros próprios","New draft without overrides"):t("Copiar parâmetros de ","Copy parameters from ")+source.id));
            if(!"stain".equals(kind)){fields.add(new JLabel(t("Espécie de destino","Destination species")));fields.add(sp);}
            if(!"species".equals(kind)){fields.add(new JLabel(t("Coloração de destino","Destination stain")));fields.add(st);}
            fields.add(new JLabel(t("Nome do perfil experimental","Experimental profile name")));fields.add(name);styleTree(fields);
            if(ProfileTheme.confirm(dialog,fields,t("Confirmar destino e criar rascunho","Confirm destination and create draft"),theme)!=0)return;
            if((!"stain".equals(kind)&&sp.getSelectedItem()==null)||(!"species".equals(kind)&&st.getSelectedItem()==null))
                throw new IllegalArgumentException(t("Selecione o destino no catálogo.","Select the catalog destination."));
            String title=name.getText().trim();if(title.isEmpty())throw new IllegalArgumentException(t("Informe um nome.","Enter a name."));
            if(source!=null){
                if(!repository.dependencies(source).isEmpty())throw new IllegalArgumentException(repository.dependencies(source));
                JTextArea summary=new JTextArea(t("Valores que serão próprios. Componentes ativos do destino serão fixados.\n","New overrides. Active target components will be pinned.\n")+sp.getSelectedItem()+" × "+st.getSelectedItem()+"\n"+("combined".equals(kind)?repository.effective(source).v:source.values).toString().replace(", ","\n"),14,48);
                summary.setEditable(false);summary.setCaretPosition(0);
                if(ProfileTheme.confirm(dialog,new JScrollPane(summary),title,theme)!=0)return;
            }else if("combined".equals(kind)){
                for(DetectionProfiles.Profile item:repository.all())if("combined".equals(item.kind)&&!item.archived&&item.species.equals(speciesKey(""+sp.getSelectedItem()))&&item.stain.equals(id(""+st.getSelectedItem()))){
                    int option=ProfileTheme.choose(dialog,item.toString(),t("Combinação existente","Existing combination"),panel,t("Abrir","Open"),t("Criar outra","Create another"));
                    if(option!=1){if(option==0)select(item);return;}break;
                }
            }
            select(repository.create(kind,title,"stain".equals(kind)?"":speciesKey(sp.getSelectedItem().toString()),"species".equals(kind)?"":st.getSelectedItem().toString(),source));
        }
        Map<String,Double> values(){LinkedHashMap<String,Double> v=new LinkedHashMap<String,Double>();for(int r=0;r<model.getRowCount();r++){String key=rowKeys.get(r);Object raw=model.getValueAt(r,2);if(raw==null||raw.toString().trim().isEmpty())continue;try{double value=Double.parseDouble(raw.toString().replace(',','.'));if(!Double.isFinite(value))throw new NumberFormatException();v.put(key,value);}catch(Exception ex){throw new IllegalArgumentException(t("Valor numérico inválido em ","Invalid numeric value for ")+key);}}return v;}
        boolean changing;
        int problemRow;
        final JLabel issues=new JLabel(" "),context=new JLabel(" ");
        final java.util.List<Properties> pending=new ArrayList<>();
        void locate(){
            if(speciesBox==null||stainBox==null)return;
            String sid=speciesKey(species),tid=id(stain);
            DetectionProfiles.Profile best=null;
            int count=0;
            for(DetectionProfiles.Profile p:repository.all())if("combined".equals(p.kind)&&!p.archived&&!LegacyProfileGate.matches(p)&&sid.equals(p.species)&&tid.equals(p.stain)){
                count++;if(best==null||p.version>=best.version)best=p;
            }
            if(original(species,stain)&&repository.find(profileId)!=null&&!repository.find(profileId).archived&&verifiable(profileSnapshot))best=repository.find(profileId);
            changing=true;selector.setSelectedItem(best);changing=false;
            context.setText((best==null?t("Nenhum perfil combinado cadastrado","No combined profile registered"):t("Versões encontradas: ","Versions found: ")+count)+" · "+sid+" × "+tid+" · "+t("Projeto: ","Project: ")+profileId);
            if(best==null)issues.setText(t("Use Nova combinação ou selecione um perfil.","Create a combination or select a profile."));
        }
        void showIssues(){
            JTextArea all=new JTextArea(Objects.toString(issues.getToolTipText(),issues.getText()),7,52);
            all.setLineWrap(true);all.setWrapStyleWord(true);all.setEditable(false);
            ProfileTheme.choose(dialog,new JScrollPane(all),t("Pendências","Requirements"),panel,t("Fechar","Close"));
        }
        void focusRow(int r){
            if(r<0||r>=model.getRowCount()||!model.isCellEditable(r,2))return;
            if(table.convertRowIndexToView(r)<0)openPanel(!technical);
            r=table.convertRowIndexToView(r);
            table.changeSelection(r,2,false,false);table.scrollRectToVisible(table.getCellRect(r,2,true));
            if(table.editCellAt(r,2))table.getEditorComponent().requestFocusInWindow();
        }
        String binding(String id){return id.isEmpty()?t("Dinâmico","Dynamic"):DetectionProfiles.NONE.equals(id)?t("Sem herança","No inheritance"):id;}
        void preview(){
            if(selected==null||rowKeys.isEmpty())return;
            use.setEnabled(false);problemRow=0;
            try{
                DetectionProfiles.Profile draft=selected.copy();draft.values.clear();draft.values.putAll(values());
                boolean combo="combined".equals(draft.kind);
                Map<String,Double> eff=combo?repository.effective(draft).v:new DetectionProfiles.Parameters().merged(null,null,draft).v;
                DetectionProfiles.Profile base=draft.copy();base.values.clear();
                Map<String,Double> inherited=combo?repository.effective(base).v:DetectionProfiles.Parameters.defaultValues();
                java.util.List<String> missing=new ArrayList<>();
                for(int r=0;r<rowKeys.size();r++){
                    String k=rowKeys.get(r);model.setValueAt(eff.get(k),r,1);model.setValueAt(originName(repository.origin(draft,k)),r,3);model.setValueAt(inherited.get(k),r,6);
                    if(Arrays.asList(DetectionProfiles.DIMENSIONS).contains(k)&&!"stain".equals(draft.kind)&&!eff.containsKey(k)){
                        if(missing.isEmpty())problemRow=r;missing.add(ParameterLabels.label(k));
                    }
                }
                String msg=repository.dependencies(draft),bad=DetectionProfiles.invalid(eff);
                if(!bad.isEmpty()){msg=bad;for(String dim:DetectionProfiles.DIMENSIONS)msg=msg.replace(dim,ParameterLabels.label(dim));problemRow=Math.max(0,rowKeys.indexOf(bad.split(" ")[0]));}
                if(guideDraft.isEmpty()&&!missing.isEmpty())msg+=t(" A detecção exige oito limites, inclusive após resfriamento. Faltam • "," Detection requires eight limits, including post-cooling. Missing • ")+String.join(", ",missing);
                if(msg.isEmpty()&&"stain".equals(draft.kind)&&draft.values.isEmpty())msg=t("Defina um parâmetro próprio","Set an override");
                if(LegacyProfileGate.matches(draft))msg=t("Histórico protegido","Protected history");
                if(msg.isEmpty()&&!guideDraft.isEmpty())msg=Guidance.summary(guideDraft,false);
                if(msg.isEmpty())msg=t("Prévia completa","Preview complete");
                else if(msg.length()>96)msg=t("Ver pendências • ","View requirements • ")+msg;
                issues.setToolTipText(msg);issues.setText(msg.length()>105?msg.substring(0,100)+" …":msg);
                issues.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                String stop=blockUse();
                use.setEnabled(stop.isEmpty());
                reason.setText(!stop.isEmpty()?stop:dirty()?t("Salve e confirme para usar a edição.","Save and confirm to use edits."):
                    !guideDraft.isEmpty()?Guidance.summary(guideDraft,false):DetectionProfiles.completeDimensions(eff)?t("Limites completos • calibre a imagem antes de detectar.","Complete limits • calibrate before detection."):manualNotice());
                if(!dirty()&&inProject()&&(guideDraft.isEmpty()&&!DetectionProfiles.completeDimensions(eff)||currentStrategy()==HeadGeometry.MANUAL))reason.setText(stop+" "+manualNotice());
                reason.setToolTipText(reason.getText());
                String state=stateOf(selected);
                if(dirty())state=t("Rascunho • ","Draft • ")+Guidance.label(Guidance.mode(guideDraft))+" · "+shapeSummary();
                if(combo){
                    boolean complete=!guideDraft.isEmpty()||DetectionProfiles.completeDimensions(eff);
                    String detection=!targetCombination()?t("Outro destino • selecione o par do projeto","Other destination • choose the project pair"):
                        !complete?t("Detecção bloqueada • faltam limites válidos","Detection blocked • valid limits required"):
                        currentStrategy()==HeadGeometry.MANUAL?t("Somente medição manual • sem estratégia específica","Manual only • no specific strategy"):
                        !repository.dependencies(draft).isEmpty()||selected.archived||LegacyProfileGate.matches(selected)?
                            t("Detecção indisponível","Detection unavailable"):
                        dirty()?t("Confirme a nova versão após salvar","Confirm the new revision after saving"):
                        !inProject()?t("Confirme o uso","Confirm use"):
                            calibratedImage()?t("Detecção disponível para revisão","Detection available for review"):
                            t("Confirme a calibração da imagem","Confirm image calibration");
                    state+="   ·   "+detection;
                    if(!guideDraft.isEmpty())reason.setText(!stop.isEmpty()?stop:dirty()?t("Salve e use no projeto.","Save and use in project."):Guidance.summary(guideDraft,false));
                    if(currentStrategy()==HeadGeometry.MANUAL&&stop.isEmpty()&&!dirty())reason.setText(manualNotice());
                    reason.setToolTipText(reason.getText());
                }
                status.setText(state);status.setToolTipText(state);
                DetectionProfiles.Profile local=repository.combination(speciesKey(species),id(stain));
                context.setText(t("Em uso: ","In use: ")+(profileVersion==0?t("Sem perfil","No profile"):versionOfProject()+" · "+Guidance.label(Guidance.mode(parameters.guidance)))+
                    "    "+t("Consultando: ","Viewing: ")+version(selected)+"    "+t("Padrão local: ","Local default: ")+version(local));
                candidates();
                if(combo)context.setToolTipText(t("Componentes de espécie e coloração: ","Species and stain components: ")+binding(draft.speciesProfileId)+" / "+binding(draft.stainProfileId));
                if(!pending.isEmpty())issues.setText(t("Importação pendente · ","Import pending · ")+issues.getText());
            }catch(RuntimeException e){
                reason.setText(t("Corrija os valores inválidos.","Correct invalid values."));status.setText(t("Rascunho • revise os valores","Draft • check values"));issues.setText(e.getMessage());issues.setToolTipText(e.getMessage());
                for(int i=0;i<rowKeys.size();i++)if(e.getMessage().endsWith(rowKeys.get(i))){problemRow=i;issues.setText(t("Número inválido • ","Invalid number • ")+ParameterLabels.label(rowKeys.get(i)));}
                for(int i=0;i<rowKeys.size();i++){model.setValueAt("—",i,1);model.setValueAt("—",i,3);}
            }
        }
        void finishCell(){if(table.isEditing()&&!table.getCellEditor().stopCellEditing())throw new IllegalArgumentException(t("Conclua a edição","Finish editing"));}
        boolean dirty(){
            if(selected==null)return false;
            try{return !guideDraft.equals(selected.guidance)||!shapeDraft.equals(shapeInitial)||!pending.isEmpty()||!values().equals(selected.values);}catch(Exception e){return true;}
        }
        boolean leave(){
            try{finishCell();}catch(Exception e){return false;}
            if(!dirty())return true;
            int response=ProfileTheme.choose(dialog,t("Há alterações pendentes.","There are unsaved changes."),"SpermTraceJ",panel,t("Cancelar","Cancel"),t("Descartar","Discard"),t("Salvar","Save"));
            if(response==2)return saveVersion();
            if(response==1){loadSelected();return true;}
            SwingUtilities.invokeLater(()->focusRow(Math.max(0,table.getSelectedRow())));return false;
        }
        void switchSelection(){
            if(changing||model==null||selected==selector.getSelectedItem())return;
            Object next=selector.getSelectedItem();changing=true;selector.setSelectedItem(selected);changing=false;
            if(!leave())return;
            changing=true;selector.setSelectedItem(next);changing=false;loadSelected();
        }
        void transfer(boolean importing){
            try{
                if(selected==null||!"combined".equals(selected.kind)||selected.archived||LegacyProfileGate.matches(selected))
                    throw new IllegalArgumentException(t("Crie ou selecione uma combinação editável.","Create or select an editable combination."));
                finishCell();
                if(dirty()){
                    int r=ProfileTheme.choose(dialog,t("Edição pendente","Pending changes"),"SpermTraceJ",panel,t("Cancelar","Cancel"),t("Manter na edição","Keep in draft"),t("Salvar","Save"),t("Descartar","Discard"));
                    if(r<=0||r==2&&!saveVersion())return;
                    if(r==3)loadSelected();
                }
                TransferPanel.open(this,repository,selected,importing);candidates();
            }catch(Exception e){ProfileTheme.choose(dialog,e.getMessage(),t("Configurar detecção","Configure detection"),panel,t("Fechar","Close"));}
        }
        void patch(Map<String,Object> fields,java.util.List<Properties> trail){
            replay=true;
            try{fields.forEach((k,v)->model.setValueAt(v,rowKeys.indexOf(k),2));pending.clear();pending.addAll(trail);}
            finally{replay=false;preview();}
        }
        void applyImport(java.util.List<Properties> group){
            Map<String,Object> before=new LinkedHashMap<>(),after=new LinkedHashMap<>();
            DetectionProfiles.Profile d=selected.copy();d.values.clear();d.values.putAll(values());
            for(Properties e:group){
                String k=e.getProperty("field");double value=Double.parseDouble(e.getProperty("proposed"));
                before.put(k,model.getValueAt(rowKeys.indexOf(k),2));after.put(k,value);d.values.put(k,value);
            }
            String error=DetectionProfiles.invalid(repository.effective(d).v);
            if(!error.isEmpty())throw new IllegalArgumentException(error);
            java.util.List<Properties> prior=new ArrayList<>(pending),next=new ArrayList<>(pending);next.addAll(group);
            patch(after,next);
            edits.addEdit(new javax.swing.undo.AbstractUndoableEdit(){
                public void undo(){super.undo();patch(before,prior);}
                public void redo(){super.redo();patch(after,next);}
            });historyState();
        }
        boolean saveVersion(){
            if(selected==null||selected.archived||LegacyProfileGate.matches(selected))return false;
            try{
                finishCell();Map<String,Double> draft=values();
                DetectionProfiles.Profile copy=selected.copy();copy.values.clear();copy.values.putAll(draft);repository.pin(copy);
                String issue=DetectionProfiles.invalid("combined".equals(copy.kind)?repository.effective(copy).v:copy.values);
                if(!issue.isEmpty())throw new IllegalArgumentException(issue);
                if(!dirty()&&selected.speciesProfileId.equals(copy.speciesProfileId)&&selected.stainProfileId.equals(copy.stainProfileId)){
                    ProfileTheme.choose(dialog,t("Nenhum valor alterado.","No value changed."),t("Salvar configuração","Save configuration"),panel,t("Fechar","Close"));return false;
                }
                for(Properties event:pending)if(matches(event.getProperty("stain",""),false).size()>1)
                    throw new IllegalStateException(t("Coloração de origem ambígua.","Ambiguous source stain."));
                StringBuilder text=new StringBuilder(selected.name+" → v"+(repository.familyIds(selected).size()+1)+"\n");
                text.append(t("Salvar preserva a versão em uso.\n","Saving preserves the revision in use.\n"));
                if(targetCombination()&&!shapeDraft.isEmpty())text.append(t("Morfotipo • ","Head shape • ")+shapeSummary()+"\n");
                text.append(Guidance.summary(guideDraft,true)).append("\n");
                if(Guidance.mode(guideDraft)==1)text.append(t("Fonte fixada para médias • ","Pinned means source • ")+Guidance.read(guideDraft).getProperty("reference")+"\n");
                text.append(t("Consulta na versão de origem • ","Consultation on source revision • ")+
                    (linkedReference().isEmpty()?t("Sem associação única","No unique link"):linkedReference())+"\n");
                text.append(t("Componente de espécie • ","Species component • ")+binding(copy.speciesProfileId)+"\n"+
                    t("Componente de coloração • ","Stain component • ")+binding(copy.stainProfileId)+"\n");
                for(String key:rowKeys)if(!Objects.equals(selected.values.get(key),draft.get(key))||repository.dependencies(selected).length()>0)
                    text.append(ParameterLabels.label(key)+" • "+Objects.toString(selected.values.get(key),"—")+" → "+Objects.toString(draft.get(key),"—")+" · "+model.getValueAt(rowKeys.indexOf(key),1)+" · "+repository.origin(copy,key)+"\n");
                for(Properties e:pending)text.append(e.getProperty("reference")+" · "+e.getProperty("field")+" · "+e.getProperty("original")+" → "+e.getProperty("proposed")+" → "+Objects.toString(draft.get(e.getProperty("field")),"—")+"\n");
                text.append(issues.getToolTipText());
                JTextArea summary=new JTextArea(text.toString(),12,56);summary.setEditable(false);summary.setCaretPosition(0);
                if(ProfileTheme.confirm(dialog,new JScrollPane(summary),t("Salvar nova versão","Save new version"),panel)!=0)return false;
                DetectionProfiles.Profile p=repository.saveNewVersion(selected,selected.name,draft,pending,shapeDraft,guideDraft);select(p);return true;
            }catch(Exception ex){
                ProfileTheme.choose(dialog,ex.getMessage()+t(" Edição mantida. Copie os valores antes de reabrir."," Draft retained. Copy values before reopening."),t("Salvar configuração","Save configuration"),panel,t("Fechar","Close"));return false;
            }
        }
        void deactivateSelected(){
            if(selected==null||!repository.isActive(selected))return;
            if(ProfileTheme.confirm(dialog,t("Desativar sem substituição automática? Versões fixadas serão preservadas.","Deactivate without automatic replacement? Pinned versions will be retained.")+" "+selected.id,"SpermTraceJ",theme)!=0)return;
            String sid=speciesKey(canonicalSpecies(speciesBox.getEditor().getItem().toString())),tid=id(stainBox.getEditor().getItem().toString());
            String oldId=repository.combinationId(sid,tid);Map<String,Double> before=repository.effective(sid,tid).v;
            repository.deactivate(selected);changed|=!oldId.equals(repository.combinationId(sid,tid))||!before.equals(repository.effective(sid,tid).v);loadSelected();
        }
        void activateSelected(){
            if(selected==null||LegacyProfileGate.matches(selected))return;
            if(ProfileTheme.confirm(dialog,t("Definir padrão local? Não altera o perfil do projeto.","Set the local default? The project profile will stay unchanged.")+" "+selected.species+" / "+selected.stain,"SpermTraceJ",theme)!=0)return;
            String sid=speciesKey(canonicalSpecies(speciesBox.getEditor().getItem().toString())),tid=id(stainBox.getEditor().getItem().toString());
            String oldId=repository.combinationId(sid,tid);Map<String,Double> before=repository.effective(sid,tid).v;
            repository.activate(selected);
            changed|=!oldId.equals(repository.combinationId(sid,tid))||!before.equals(repository.effective(sid,tid).v)
                ||("combined".equals(selected.kind)&&selected.id.equals(repository.combinationId(sid,tid)));
            loadSelected();
        }
    }
}
