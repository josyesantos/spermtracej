package spermtracej.v088test;

import ij.gui.Roi;
import ij.gui.Toolbar;
import ij.process.FloatPolygon;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import javax.swing.SwingUtilities;
import javax.swing.MenuSelectionManager;
import javax.swing.text.JTextComponent;

/** Session history scoped to each image. A mouse gesture contributes one step. */
final class EditHistory {
    final Sperm_Morphometry app;
    final Map<Integer,Deque<Step>> histories=new HashMap<>();
    final Map<Integer,Deque<Step>> redos=new HashMap<>();
    static Roi copy(Roi r){return r==null?null:(Roi)r.clone();}
    static double[] copy(double[] a){return a==null?null:a.clone();}
    static boolean same(Roi a,Roi b){
        if(a==null||b==null)return a==b;
        if(a.getType()!=b.getType())return false;
        FloatPolygon p=a.getFloatPolygon(), q=b.getFloatPolygon();
        if(p.npoints!=q.npoints)return false;
        for(int i=0;i<p.npoints;i++)if(p.xpoints[i]!=q.xpoints[i]||p.ypoints[i]!=q.ypoints[i])return false;
        return true;
    }
    final class Step {
        final int image=app.active.getID();
        final Sperm_Morphometry.Entry head=app.selected;
        final Roi selection=copy(app.active.getRoi());
        final Sperm_Morphometry.Entry target;
        final Roi contour;
        final double[] axis,width;
        final String status,method;
        final boolean editing=app.axisEditing, transverse=app.widthEditing;
        final int tool=Toolbar.getToolId();
        Sperm_Morphometry.Entry created;
        int createdIndex=-1;
        Step(){this(app.selected);}
        Step(Sperm_Morphometry.Entry target){
            this.target=target;
            contour=target==null?null:copy(target.roi);
            axis=target==null?null:copy(target.axis);
            width=target==null?null:copy(target.width);
            status=target==null?null:target.status;
            method=target==null?null:target.method;
        }
        Step inverse(){
            Step step=new Step(target);
            step.created=created;
            if(created!=null)step.createdIndex=app.objects(app.active).indexOf(created);
            return step;
        }
        void restore(){
            if(created!=null){
                java.util.List<Sperm_Morphometry.Entry> entries=app.objects(app.active);
                entries.remove(created);
                if(createdIndex>=0)entries.add(createdIndex,created);
            }
            app.selected=head;
            if(target!=null){target.roi=copy(contour);target.axis=copy(axis);target.width=copy(width);target.status=status;target.method=method;}
            app.axisEditing=editing;app.widthEditing=transverse;
            app.clearLines(app.active);
            if(selection==null)app.active.deleteRoi();else app.active.setRoi(copy(selection));
            if(head!=null)app.showLines();
            Toolbar.getInstance().setTool(tool);
            app.refresh();
        }
    }
    EditHistory(Sperm_Morphometry app){this.app=app;}
    void push(Step step){
        redos.remove(step.image);
        Deque<Step> history=histories.computeIfAbsent(step.image,k->new ArrayDeque<>());
        history.push(step);if(history.size()>100)history.removeLast();
    }
    void checkpoint(){push(new Step());}
    void undo(){replay(false);}
    void redo(){replay(true);}
    void replay(boolean redo){
        if(app.manualDraft!=null){
            app.manualDraft.replay(redo);
            app.say(app.manualHint());
            return;
        }
        Map<Integer,Deque<Step>> source=redo?redos:histories;
        Map<Integer,Deque<Step>> destination=redo?histories:redos;
        Deque<Step> history=app.active==null?null:source.get(app.active.getID());
        if(history==null||history.isEmpty()){
            app.say(redo?app.ui.t("Nada para refazer nesta imagem.","Nothing to redo in this image."):
                         app.ui.t("Nada para desfazer nesta imagem.","Nothing to undo in this image."));
            return;
        }
        Step step=history.pop();
        destination.computeIfAbsent(step.image,k->new ArrayDeque<>()).push(step.inverse());
        step.restore();
        app.scheduleAutosave();
        app.say(redo?app.ui.t("Um passo refeito.","Redid one step."):app.ui.t("Um passo desfeito.","Undid one step."));
    }
    boolean dispatchShortcut(KeyEvent e){
        if(app.saving||e.getID()!=KeyEvent.KEY_PRESSED||e.isConsumed()||e.isAltDown()||e.isShiftDown()||
           (!app.frame.isShowing()&&!app.workspace.expanded))return false;
        Component source=e.getComponent();
        if(source==null||source instanceof JTextComponent||source instanceof TextComponent)return false;
        Window window=source instanceof Window?(Window)source:SwingUtilities.getWindowAncestor(source);
        if(window!=app.frame&&window!=app.ui.drawer&&(app.active==null||window!=app.active.getWindow()))return false;
        if((app.list!=null&&app.list.isPopupVisible())||MenuSelectionManager.defaultManager().getSelectedPath().length!=0)return false;
        boolean modified=e.isControlDown()||e.isMetaDown();
        Sperm_Morphometry.Action action;
        switch(e.getKeyCode()){
            case KeyEvent.VK_Z:if(!modified)return false;action=this::undo;break;
            case KeyEvent.VK_Y:if(!modified)return false;action=this::redo;break;
            case KeyEvent.VK_S:if(!e.isControlDown()||e.isMetaDown())return false;action=app::saveProjectAsync;break;
            case KeyEvent.VK_ENTER:if(modified)return false;action=app::accept;break;
            case KeyEvent.VK_DELETE:case KeyEvent.VK_BACK_SPACE:
                if(modified)return false;
                action=app.manualDraft!=null?app::manualBackspace:app::reject;break;
            case KeyEvent.VK_ESCAPE:
                if(modified||app.ui.drawer!=null&&app.ui.drawer.isShowing())return false;
                action=app::reject;break;
            default:return false;
        }
        e.consume();
        try{action.run();}catch(Exception ex){ij.IJ.error("SpermTraceJ",ex.getMessage());}
        return true;
    }
    void install(){
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(this::dispatchShortcut);
        Toolkit.getDefaultToolkit().addAWTEventListener(new AWTEventListener(){
            Step before;
            public void eventDispatched(AWTEvent event){
                MouseEvent e=(MouseEvent)event;
                if(app.active==null||e.getSource()!=app.active.getCanvas()||app.selected==null)return;
                if(e.getID()==MouseEvent.MOUSE_PRESSED){
                    before=null;
                    if(e.getButton()==MouseEvent.BUTTON1&&app.selected.status.equals("PENDENTE")&&
                       (app.axisEditing||Toolbar.getToolId()==Toolbar.POLYGON))before=new Step();
                }else if(e.getID()==MouseEvent.MOUSE_RELEASED&&before!=null){
                    Step gesture=before;before=null;
                    SwingUtilities.invokeLater(()->{
                        if(app.active!=null&&app.active.getID()==gesture.image&&app.selected==gesture.head&&
                           !same(gesture.selection,app.active.getRoi())){push(gesture);app.scheduleAutosave();}
                    });
                }
            }
        },AWTEvent.MOUSE_EVENT_MASK);
    }
}
