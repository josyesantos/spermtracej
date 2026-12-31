package spermtracej.v088test;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.util.*;
import java.util.List;
import java.util.concurrent.CancellationException;
import static spermtracej.v088test.ReportCollection.Photo;
import static spermtracej.v088test.ReportStats.Cell;

/** Geometry in micrometres; grid intensities describe within-unit, then between-unit occupancy. */
final class ContourTrends {
    static final int SIZE=144;
    final Map<List<String>,Group> groups=new LinkedHashMap<>();
    double span=1;
    static final class Observation {
        final Photo photo;
        final int entry;
        final Object unit;
        final Cell cell;
        final String initialIssue;
        Shape outline;
        String issue;
        Observation(Photo photo,int entry,Object unit){
            this.photo=photo;this.entry=entry;this.unit=unit;cell=photo.measured.get(entry);
            initialIssue=photo.issues.get(entry);
        }
    }
    static final class Group {
        final List<Observation> observations=new ArrayList<>();
        final Map<Object,Integer> units=new HashMap<>();
        int used;
        BufferedImage overlay,occupancy;
        double[] fractions;
    }
    ContourTrends(AnalysisPlan plan){
        for(List<String> key:plan.groups.keySet())groups.put(key,new Group());
        for(Map.Entry<Photo,List<String>> item:plan.selection.entrySet()){
            Photo p=item.getKey();Group group=groups.get(item.getValue());
            for(int entry:p.accepted.keySet())if(!p.excluded.contains(entry)){
                Object unit;
                switch(plan.config.unit){
                    case IMAGE: unit=p;break;
                    case ANIMAL: unit=p.value(1);break;
                    case EJACULATE: unit=AnalysisPlan.sample(p);break;
                    default: unit=Arrays.asList(p,entry);
                }
                group.observations.add(new Observation(p,entry,unit));
            }
        }
    }
    void compute(){
        for(Group group:groups.values())for(Observation o:group.observations){
            if(Thread.currentThread().isInterrupted())throw new CancellationException();
            if(o.cell==null||o.cell.roi==null||!ReportStats.valid(o.photo.scale)){
                o.issue=o.initialIssue!=null?o.initialIssue:"ROI / calibração indisponível · unavailable";continue;
            }
            try{
                double angle=RepresentativeGallery.longitudinalAngle(o.cell);
                AffineTransform physical=AffineTransform.getScaleInstance(o.photo.scale,o.photo.scale);
                physical.concatenate(RepresentativeGallery.pose(o.cell.roi.getBounds(),angle));
                Shape outline=physical.createTransformedShape(CollectionWorkspace.shapeOf(o.cell.roi));
                Rectangle2D b=outline.getBounds2D();
                double radius=Math.max(Math.max(Math.abs(b.getMinX()),Math.abs(b.getMaxX())),
                                       Math.max(Math.abs(b.getMinY()),Math.abs(b.getMaxY())));
                if(!(radius>0)||!Double.isFinite(radius))throw new IllegalArgumentException();
                span=Math.max(span,2.3*radius);o.outline=outline;
                group.units.merge(o.unit,1,Integer::sum);group.used++;
            }catch(IllegalArgumentException invalid){o.issue="Eixo ou contorno inválido · Invalid axis or outline";}
        }
        for(Group group:groups.values())if(group.used>0)rasterize(group);
    }
    private void rasterize(Group group){
        BufferedImage mask=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_BYTE_GRAY);
        byte[] pixels=((DataBufferByte)mask.getRaster().getDataBuffer()).getData();
        group.overlay=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_RGB);
        group.fractions=new double[SIZE*SIZE];
        Graphics2D lines=group.overlay.createGraphics(),fill=mask.createGraphics();
        try{
            lines.setColor(Color.WHITE);lines.fillRect(0,0,SIZE,SIZE);
            lines.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            lines.setColor(new Color(0,0,0,Math.max(32,Math.min(210,220/(int)Math.sqrt(group.used)))));
            fill.setColor(Color.WHITE);
            AffineTransform screen=AffineTransform.getTranslateInstance(SIZE/2.,SIZE/2.);
            screen.scale(SIZE/span,SIZE/span);
            for(Observation o:group.observations)if(o.outline!=null){
                if(Thread.currentThread().isInterrupted())throw new CancellationException();
                Shape shape=screen.createTransformedShape(o.outline);lines.draw(shape);
                Arrays.fill(pixels,(byte)0);fill.fill(shape);
                double weight=1./group.units.size()/group.units.get(o.unit);
                for(int i=0;i<pixels.length;i++)if(pixels[i]!=0)group.fractions[i]+=weight;
            }
        }finally{lines.dispose();fill.dispose();}
        group.occupancy=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_RGB);
        for(int i=0;i<group.fractions.length;i++){
            int gray=(int)Math.round(255*(1-Math.min(1,group.fractions[i])));
            group.occupancy.setRGB(i%SIZE,i/SIZE,gray*0x010101);
        }
    }
}
