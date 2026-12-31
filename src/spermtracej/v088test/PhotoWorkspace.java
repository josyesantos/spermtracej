package spermtracej.v088test;

import ij.IJ;
import ij.ImageJ;
import ij.ImagePlus;
import ij.gui.ImageCanvas;
import ij.gui.ImageWindow;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.IdentityHashMap;
import java.util.Map;

/** Tiles the actual ImageJ windows. All navigation is in image coordinates. */
final class PhotoWorkspace {
    private final Sperm_Morphometry app;
    private final Map<Window,Rectangle> previousBounds = new IdentityHashMap<Window,Rectangle>();
    private final Map<Frame,Integer> previousStates = new IdentityHashMap<Frame,Integer>();
    private JWindow strip;
    private final Timer zoomMonitor;
    private ImageWindow wheelWindow;
    private Rectangle normalBounds;
    private final MouseWheelListener photoWheel = this::wheel;
    private final ComponentAdapter trackNormal = new ComponentAdapter() {
        @Override public void componentMoved(ComponentEvent event) { remember(event); }
        @Override public void componentResized(ComponentEvent event) { remember(event); }
        private void remember(ComponentEvent event) {
            if (event.getComponent()==wheelWindow && wheelWindow.getExtendedState()==Frame.NORMAL)
                normalBounds=wheelWindow.getBounds();
        }
    };
    boolean expanded;

    private void detachWheel() {
        if (wheelWindow==null) return;
        wheelWindow.removeComponentListener(trackNormal);
        wheelWindow.removeMouseWheelListener(photoWheel);
        wheelWindow.addMouseWheelListener(wheelWindow);
        wheelWindow=null;
    }

    private void attachWheel(ImageWindow window) {
        if (window==wheelWindow) return;
        detachWheel();
        for (MouseWheelListener listener : window.getMouseWheelListeners()) {
            if (listener!=window) continue;
            window.removeMouseWheelListener(window);
            window.addMouseWheelListener(photoWheel);
            wheelWindow=window;
            normalBounds=window.getBounds();
            window.addComponentListener(trackNormal);
            break;
        }
    }

    private void wheel(MouseWheelEvent event) {
        ImageWindow win=(ImageWindow)event.getComponent();
        if (win.getImagePlus()!=app.active || !(event.isControlDown() || event.isShiftDown())) {
            win.mouseWheelMoved(event);
            return;
        }
        if (event.getWheelRotation()==0) return;
        ImageCanvas canvas=win.getCanvas();
        Point cursor=SwingUtilities.convertPoint(win,event.getPoint(),canvas);
        zoomAt(app.active,event.getWheelRotation()<0,canvas.offScreenX(cursor.x),canvas.offScreenY(cursor.y));
        event.consume();
    }

    static final class Placement {
        final Rectangle bounds;
        final int state;
        final double magnification;
        final boolean automatic;

        Placement(Rectangle bounds,int state,double magnification,boolean automatic) {
            this.bounds=bounds;
            this.state=state;
            this.magnification=magnification;
            this.automatic=automatic;
        }
    }

    Placement placement(ImagePlus image) {
        ImageWindow window=image==null?null:image.getWindow();
        if(window==null)return null;
        int state=window.getExtendedState() & Frame.MAXIMIZED_BOTH;
        Rectangle bounds=state!=0&&window==wheelWindow&&normalBounds!=null
                ? new Rectangle(normalBounds):window.getBounds();
        boolean automatic=state==0&&window==tiledImage&&bounds.equals(tiledImageBounds);
        return new Placement(bounds,state,window.getCanvas().getMagnification(),automatic);
    }

    void showJob(Placement placement) {
        if(!SwingUtilities.isEventDispatchThread()){
            SwingUtilities.invokeLater(()->showJob(placement));
            return;
        }
        ImagePlus image=app.active;
        ImageWindow window=image==null?null:image.getWindow();
        if(window==null)return;
        if(placement==null){arrange(true);return;}
        attachWheel(window);
        boolean fits=desktop().contains(placement.bounds);
        if((!placement.automatic&&fits)||!arrangeWindows()){
            if(fits){
                place(window,placement.bounds);
                normalBounds=new Rectangle(placement.bounds);
                window.setExtendedState(placement.state);
                window.validate();
            }
        }
        double scale=app.sameScale.isSelected()?placement.magnification:fitScale(image);
        renderScale(image,scale,image.getWidth()/2.0,image.getHeight()/2.0);
    }

    PhotoWorkspace(Sperm_Morphometry app) {
        this.app=app;
        zoomMonitor=new Timer(120,event->app.ui.updateZoom());
    }

    private Rectangle desktop() {
        GraphicsConfiguration gc=app.frame.getGraphicsConfiguration();
        return workArea(gc.getBounds(),Toolkit.getDefaultToolkit().getScreenInsets(gc));
    }

    static Rectangle workArea(Rectangle monitor,Insets reserved) {
        return new Rectangle(monitor.x+reserved.left,monitor.y+reserved.top,
                monitor.width-reserved.left-reserved.right,monitor.height-reserved.top-reserved.bottom);
    }

    private void place(Frame frame,Rectangle bounds) {
        if(!previousBounds.containsKey(frame)){
            previousBounds.put(frame,frame.getBounds());
            previousStates.put(frame,frame.getExtendedState());
        }
        if(frame.getExtendedState()!=Frame.NORMAL)frame.setExtendedState(Frame.NORMAL);
        setBounds(frame,bounds);
    }

    private static void setBounds(Window window,Rectangle bounds){
        if(!window.getBounds().equals(bounds))window.setBounds(bounds);
        window.validate();
    }

    private Rectangle tiledPanelBounds,tiledWorkArea,tiledImageBounds;
    private ImageWindow tiledImage;

    static Rectangle panelBounds(Rectangle area,Rectangle previous,int decoration){
        int w=Math.min(area.width/2,Math.min(490+decoration,Math.max(355,area.width*30/100)));
        if(previous!=null&&area.contains(previous)&&previous.width>=300)return new Rectangle(previous);
        return new Rectangle(area.x+area.width-w,area.y,w,area.height);
    }

    static Insets resizeBands(boolean windows,boolean decorated,Insets peer){
        if(!windows||!decorated)return new Insets(0,0,0,0);
        // The top inset contains the title bar. Side/bottom compensation
        // stays inside the peer's non-client frame.
        return new Insets(0,Math.max(0,peer.left),Math.max(0,peer.bottom),Math.max(0,peer.right));
    }

    private static Insets peerInsets(Frame frame){
        // ImageWindow.getInsets() adds padding that depends on the photo/zoom.
        return frame instanceof ImageWindow?((ImageWindow)frame).getInsets(false):frame.getInsets();
    }

    private static Insets resizeBands(Frame frame){
        if(frame==null||!frame.isShowing())return new Insets(0,0,0,0);
        String os=System.getProperty("os.name","");
        boolean dwm=os.startsWith("Windows")&&!os.matches("Windows (XP|Vista|7|8)(\\..*)?");
        return resizeBands(dwm,!frame.isUndecorated(),peerInsets(frame));
    }

    static Rectangle outerBounds(Rectangle area,Rectangle tile,Insets bands){
        Rectangle outer=new Rectangle(tile.x-bands.left,tile.y,
                tile.width+bands.left+bands.right,tile.height+bands.bottom);
        return area.intersection(outer);
    }

    void restoreLayout(){
        if(!SwingUtilities.isEventDispatchThread()){
            SwingUtilities.invokeLater(this::restoreLayout);
            return;
        }
        tiledWorkArea=null;
        arrange(false);
    }

    void arrange(boolean fit) {
        if(!SwingUtilities.isEventDispatchThread()){
            SwingUtilities.invokeLater(()->arrange(fit));
            return;
        }
        ImagePlus image=app.active;
        ImageCanvas canvas=image==null?null:image.getCanvas();
        Rectangle source=canvas==null?null:new Rectangle(canvas.getSrcRect());
        double scale=canvas==null?1:canvas.getMagnification();
        if(arrangeWindows()&&canvas!=null&&image.getWindow()!=null){
            if(fit){canvas.fitToWindow();canvas.repaint();}
            else renderScale(image,scale,source.getCenterX(),source.getCenterY());
        }
        if(app.ui!=null)app.ui.updateZoom();
    }

    private boolean arrangeWindows(){
        zoomMonitor.start();
        Rectangle area=desktop();
        JFrame panel=app.frame;
        Insets peer=panel.getInsets(),panelBands=resizeBands(panel);
        Rectangle current=panel.getBounds();
        boolean sameDesktop=area.equals(tiledWorkArea);
        boolean manualPanel=sameDesktop&&tiledPanelBounds!=null&&!tiledPanelBounds.equals(current)
                &&area.contains(current)&&panel.getExtendedState()==Frame.NORMAL;
        Rectangle tile=panelBounds(area,null,peer.left+peer.right);
        if(manualPanel)tile.x=current.x+panelBands.left;
        int leftWidth=expanded?area.width:tile.x-area.x;
        // Respect freely moved/resized windows until the next explicit restore.
        if(!expanded&&manualPanel&&leftWidth<Math.min(300,area.width/2))return false;

        ImageJ fiji=IJ.getInstance();
        int barHeight=fiji==null?0:Math.min(area.height/2,Math.max(66,fiji.getPreferredSize().height));
        int toolbarWidth=expanded?leftWidth-Math.min(340,leftWidth/2):leftWidth;
        if(fiji!=null){
            if(!fiji.isVisible())fiji.setVisible(true);
            Rectangle toolbar=new Rectangle(area.x,area.y,toolbarWidth,barHeight);
            place(fiji,outerBounds(area,toolbar,resizeBands(fiji)));
        }
        if(!expanded&&!manualPanel){
            setBounds(panel,outerBounds(area,tile,panelBands));
            tiledPanelBounds=panel.getBounds();
        }else if(expanded&&strip!=null){
            setBounds(strip,new Rectangle(area.x+toolbarWidth,area.y,area.width-toolbarWidth,barHeight));
            strip.setVisible(true);
        }
        tiledWorkArea=area;
        ImagePlus image=app.active;
        ImageWindow window=image==null?null:image.getWindow();
        if(window!=null&&window.isShowing()){
            attachWheel(window);
            Rectangle photo=new Rectangle(area.x,area.y+barHeight,leftWidth,area.height-barHeight);
            place(window,outerBounds(area,photo,resizeBands(window)));
            tiledImage=window;
            tiledImageBounds=window.getBounds();
            normalBounds=new Rectangle(tiledImageBounds);
        }
        app.debug("Layout Java: work="+area+" transform="+panel.getGraphicsConfiguration().getDefaultTransform()
                +" panel="+geometry(panel)+" Fiji="+geometry(fiji)+" image="+geometry(window));
        return true;
    }

    private static String geometry(Frame frame){
        return frame==null?"—":frame.getBounds()+" insets="+peerInsets(frame)+" bands="+resizeBands(frame);
    }

    ImagePlus photo() {
        ImageWindow current=ij.WindowManager.getCurrentWindow();
        ImagePlus im=current!=null && current.isShowing()?current.getImagePlus():app.active;
        if(im==null || im.getWindow()==null || !im.getWindow().isShowing()) return null;
        return im;
    }

    private Dimension available(ImagePlus im) {
        ImageWindow win=im.getWindow();
        Insets i=win.getInsets(false);
        return new Dimension(Math.max(20,win.getWidth()-i.left-i.right-10),
                Math.max(20,win.getHeight()-i.top-i.bottom-win.getSliderHeight()-10));
    }

    private double fitScale(ImagePlus im) {
        Dimension d=available(im);
        return Math.min(d.width/(double)im.getWidth(),d.height/(double)im.getHeight());
    }

    private void viewport(double scale,double cx,double cy) {
        ImagePlus im=photo();
        if(im==null) return;
        Dimension d=available(im);
        double mag=Math.max(fitScale(im),Math.min(32,scale));
        int w=Math.max(1,Math.min(im.getWidth(),(int)Math.floor(d.width/mag)));
        int h=Math.max(1,Math.min(im.getHeight(),(int)Math.floor(d.height/mag)));
        int x=Math.max(0,Math.min(im.getWidth()-w,(int)Math.round(cx-w/2.0)));
        int y=Math.max(0,Math.min(im.getHeight()-h,(int)Math.round(cy-h/2.0)));
        ImageCanvas canvas=im.getCanvas();
        canvas.setDrawingSize((int)Math.round(w*mag),(int)Math.round(h*mag));
        canvas.setSourceRect(new Rectangle(x,y,w,h));
        canvas.setMagnification(mag);
        im.getWindow().validate();
        canvas.repaint();
        if(app.ui!=null) app.ui.updateZoom();
    }

    void fitImage() {
        ImagePlus im=photo();
        if(im==null) return;
        im.getCanvas().fitToWindow();
        im.getCanvas().repaint();
        app.ui.updateZoom();
    }

    private Rectangle selectedHead(ImagePlus im) {
        if(im!=app.active || app.selected==null || app.selected.status.equals("DESCARTADO"))return null;
        ij.gui.Roi live=im.getRoi();
        return live!=null && live.isArea()?live.getBounds():app.selected.roi.getBounds();
    }

    void zoom(double factor) {
        ImagePlus im=photo();
        if(im==null)return;
        ImageCanvas canvas=im.getCanvas();
        Rectangle view=new Rectangle(canvas.getSrcRect());
        Rectangle head=selectedHead(im);
        Rectangle anchor=head!=null && view.contains(head.getCenterX(),head.getCenterY())?head:view;
        if(im!=app.active) return;
        zoomAt(im,factor>1,anchor.getCenterX(),anchor.getCenterY());
    }

    private void zoomAt(ImagePlus im,boolean enlarge,double cx,double cy) {
        ImageCanvas canvas=im.getCanvas();
        double old=canvas.getMagnification();
        double mag=enlarge?ImageCanvas.getHigherZoomLevel(old):ImageCanvas.getLowerZoomLevel(old);
        if(mag==old) return;
        renderScale(im,mag,cx,cy);
    }

    private void renderScale(ImagePlus im,double mag,double cx,double cy) {
        ImageCanvas canvas=im.getCanvas();
        applyZoom(im,canvas,available(im),mag,cx,cy);
        ImageWindow win=im.getWindow();
        win.invalidate();
        win.validate();
        canvas.repaint();
        app.ui.updateZoom();
    }

    static void applyZoom(ImagePlus im, ImageCanvas canvas, Dimension available,
                          double mag,double cx,double cy) {
        int w=Math.max(1,Math.min(im.getWidth(),(int)(available.width/mag)));
        int h=Math.max(1,Math.min(im.getHeight(),(int)(available.height/mag)));
        int x=Math.max(0,Math.min(im.getWidth()-w,(int)Math.round(cx-w/2.0)));
        int y=Math.max(0,Math.min(im.getHeight()-h,(int)Math.round(cy-h/2.0)));
        canvas.setScaleToFit(false);
        canvas.setDrawingSize(Math.max(1,(int)Math.round(w*mag)),Math.max(1,(int)Math.round(h*mag)));
        canvas.setSourceRect(new Rectangle(x,y,w,h));
        canvas.setMagnification(mag);
    }

    private void moveTo(ImagePlus im,double cx,double cy) {
        ImageCanvas canvas=im.getCanvas();
        Rectangle view=new Rectangle(canvas.getSrcRect());
        view.x=Math.max(0,Math.min(im.getWidth()-view.width,(int)Math.round(cx-view.width/2.0)));
        view.y=Math.max(0,Math.min(im.getHeight()-view.height,(int)Math.round(cy-view.height/2.0)));
        double mag=canvas.getMagnification();
        canvas.setSourceRect(view);
        canvas.setMagnification(mag);
        canvas.repaint();
    }

    void pan(int dx,int dy) {
        ImagePlus im=photo();
        if(im==null)return;
        Rectangle view=im.getCanvas().getSrcRect();
        if((dx!=0 && view.width==im.getWidth()) || (dy!=0 && view.height==im.getHeight())){
            app.say(app.ui.t("Amplie a foto para navegar nessa direção.","Zoom in to pan in this direction."));
            return;
        }
        moveTo(im,view.getCenterX()+dx*Math.max(1,view.width/4),view.getCenterY()+dy*Math.max(1,view.height/4));
    }

    void center() {
        ImagePlus im=photo();
        if(im==null)return;
        Rectangle head=selectedHead(im);
        if(head==null){
            app.say(app.ui.t("Selecione uma cabeça nesta imagem.","Select a head in this image."));
            return;
        }
        Rectangle view=im.getCanvas().getSrcRect();
        if(view.width==im.getWidth() || view.height==im.getHeight())
            viewport(Math.max(im.getCanvas().getMagnification(),fitScale(im)*4),head.getCenterX(),head.getCenterY());
        else moveTo(im,head.getCenterX(),head.getCenterY());
    }

    void toggleExpanded() {
        expanded=!expanded;
        if(expanded){
            app.ui.closeDrawer();
            strip=new JWindow();
            strip.setContentPane(app.ui.compactBar());
            strip.setAlwaysOnTop(true);
            app.frame.setVisible(false);
        } else {
            if(strip!=null)strip.dispose();
            strip=null;
            app.frame.setVisible(true);
        }
        arrange(false);
    }

    void closePhotoWindow(ImagePlus image) {
        app.preview.leave(image);
        ImageWindow window=image.getWindow();
        if(window==null)return;
        if(window==wheelWindow) detachWheel();
        if(window==tiledImage){tiledImage=null;tiledImageBounds=null;}
        previousBounds.remove(window);
        previousStates.remove(window);
        boolean changed=image.changes;
        image.hide();
        image.changes=changed;
    }

    void release() {
        detachWheel();
        zoomMonitor.stop();
        if(strip!=null)strip.dispose();
        strip=null;expanded=false;
        for(Map.Entry<Window,Rectangle> item:previousBounds.entrySet()) {
            Window window=item.getKey();
            if(window.isDisplayable()){
                window.setBounds(item.getValue());
                if(window instanceof Frame)((Frame)window).setExtendedState(previousStates.get(window));
            }
        }
        previousBounds.clear();previousStates.clear();
        tiledWorkArea=null;tiledPanelBounds=null;tiledImageBounds=null;tiledImage=null;
    }
}
