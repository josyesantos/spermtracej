package spermtracej.v088test;

import ij.ImagePlus;
import ij.gui.Overlay;
import ij.gui.PolygonRoi;
import ij.gui.Roi;
import java.awt.Color;
import java.awt.Point;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import static spermtracej.v088test.PortableProjects.t;

/** Transient trace. Only a confirmed, valid polygon becomes a measurement entry. */
final class ManualHeadDraft {
    final ImagePlus image;
    private final List<Point> points=new ArrayList<>();
    private final Deque<List<Point>> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private Overlay lockedOverlay;
    private boolean selectable;
    private Roi trace;
    private boolean tracing,correcting,extending,closedPreview;
    private int vertex=-1;
    private List<Point> beforeGesture;
    String issue;

    ManualHeadDraft(ImagePlus image){
        this.image=image;
        lock(image.getOverlay());
    }
    boolean hasPoints(){return !points.isEmpty();}
    List<Point> points(){return new ArrayList<>(points);}
    boolean editing(){return issue!=null;}
    boolean canFinish(){return editing()&&!inGesture();}
    boolean inGesture(){return tracing||correcting||extending;}

    void press(Point p,boolean extend,double pixelStep){
        if(inGesture())pause();
        if(!hasPoints()){
            points.add(p);
            tracing=true;
        }else if(editing()&&extend){
            beforeGesture=points();
            extending=true;
        }else if(editing()){
            double tolerance=8*pixelStep;
            vertex=nearest(p,tolerance);
            if(vertex>=0){
                beforeGesture=points();
                correcting=true;
            }
        }
    }
    private int nearest(Point p,double max){
        int index=-1;
        for(int i=0;i<points.size();i++){
            double distance=points.get(i).distance(p);
            if(distance<=max){max=distance;index=i;}
        }
        return index;
    }
    void drag(Point p){
        if(correcting)points.set(vertex,p);
        else if(tracing||extending)sample(p,800);
        render();
    }
    private void sample(Point p,double minimum){
        if(points.isEmpty()||points.get(points.size()-1).distance(p)>=minimum)points.add(p);
    }

    /** Only the release ending the first trace is a request to close the polygon. */
    boolean release(Point p){
        boolean close=tracing;
        if(tracing||extending)sample(p,300);
        endGesture();render();
        return close;
    }
    private void endGesture(){
        if(correcting||extending)record(beforeGesture);
        tracing=false;correcting=false;extending=false;vertex=-1;beforeGesture=null;
    }
    void pause(){
        if(tracing)issue=t("Traçado pausado.","Trace paused.");
        endGesture();render();
    }
    void refuse(String reason){issue=reason;closedPreview=true;render();}
    void removeLast(){
        if(!canFinish()||points.size()<=1)return;
        List<Point> previous=points();
        points.remove(points.size()-1);
        record(previous);render();
    }
    private void record(List<Point> previous){
        if(previous.equals(points))return;
        undo.push(previous);redo.clear();
        if(undo.size()>100)undo.removeLast();
    }
    boolean replay(boolean forward){
        if(!canFinish())return false;
        Deque<List<Point>> source=forward?redo:undo,dest=forward?undo:redo;
        if(source.isEmpty())return false;
        dest.push(points());
        points.clear();points.addAll(source.pop());render();
        return true;
    }

    Roi outline(){
        return polygon(points,false,Roi.POLYGON);
    }
    static Roi smoothed(List<Point> points){
        return polygon(points,true,Roi.POLYGON);
    }
    private static Roi polygon(List<Point> pts,boolean smooth,int type){
        int n=pts.size();
        float[] x=new float[n],y=new float[n];
        for(int i=0;i<n;i++){
            Point c=pts.get(i);
            if(smooth){
                Point a=pts.get((i+n-1)%n),b=pts.get((i+1)%n);
                x[i]=(float)((a.x+c.x*2.0+b.x)/4000.0);
                y[i]=(float)((a.y+c.y*2.0+b.y)/4000.0);
            }else{x[i]=c.x/1000f;y[i]=c.y/1000f;}
        }
        PolygonRoi result=new PolygonRoi(x,y,n,type);
        result.setStrokeColor(Color.yellow);
        return result;
    }
    private void lock(Overlay overlay){
        if(lockedOverlay==overlay)return;
        if(lockedOverlay!=null){
            if(trace!=null)lockedOverlay.remove(trace);
            lockedOverlay.selectable(selectable);
        }
        trace=null;
        lockedOverlay=overlay;
        if(overlay!=null){
            selectable=overlay.isSelectable();
            overlay.selectable(false);
        }
    }
    void render(){
        Overlay current=image.getOverlay();
        if(points.size()<2){
            if(current!=null&&trace!=null){current.remove(trace);trace=null;image.setOverlay(current);}
            return;
        }
        if(current==null)current=new Overlay();
        lock(current);
        if(trace!=null)current.remove(trace);
        List<Point> visible=points();
        if(closedPreview&&!extending)visible.add(visible.get(0));
        trace=polygon(visible,false,Roi.POLYLINE);
        trace.setName("SpermTraceJ_manual_preview");
        trace.setStrokeColor(editing()?new Color(255,170,35):Color.yellow);
        current.add(trace);image.setOverlay(current);
    }
    void close(){
        Overlay current=image.getOverlay();
        lock(null);
        if(current!=null)image.setOverlay(current);
    }
}
