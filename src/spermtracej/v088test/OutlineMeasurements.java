package spermtracej.v088test;

import ij.gui.Roi;
import ij.gui.ShapeRoi;
import ij.process.FloatPolygon;
import ij.process.ImageProcessor;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.util.Arrays;
import static spermtracej.v088test.PortableProjects.t;

/** Validation and availability, separate from the unchanged chord method. */
final class OutlineMeasurements {
    final String geometryIssue;
    final String dimensionIssue;
    final double[] values;
    final double[] lines;

    private OutlineMeasurements(String geometryIssue,String dimensionIssue,double[] values,double[] lines){
        this.geometryIssue=geometryIssue;this.dimensionIssue=dimensionIssue;this.values=values;this.lines=lines;
    }

    private static double[] missing(int size){
        double[] values=new double[size];Arrays.fill(values,Double.NaN);return values;
    }

    String issue(){return geometryIssue==null?dimensionIssue:geometryIssue;}

    static double[] readGuide(java.util.Properties p,String prefix,boolean present){
        if(!present)return null;
        double[] line=new double[4];
        for(int i=0;i<4;i++)line[i]=ReportStats.number(p,prefix+i);
        return line;
    }

    static boolean hasWidth(java.util.Properties p,String key){
        for(int i=0;i<4;i++)if(p.containsKey(key+"width."+i))return true;
        return false;
    }

    private static boolean guideValid(double[] line){
        if(line==null)return true;
        if(line.length!=4)return false;
        for(double v:line)if(!Double.isFinite(v))return false;
        double span=HeadChords.span(line);
        return Double.isFinite(span)&&span>HeadChords.EPS;
    }

    private static double cross(double ux,double uy,double vx,double vy){return ux*vy-uy*vx;}

    static String geometryIssue(Roi roi,double width,double height){
        if(roi==null||!roi.isArea())return t("ROI sem área","Not an area ROI");
        FloatPolygon p=roi.getFloatPolygon();
        if(p==null||p.npoints<3)return t("Menos de três vértices","Fewer than three vertices");
        float[] x=new float[p.npoints],y=new float[p.npoints];
        int n=0;
        for(int i=0;i<p.npoints;i++){
            float a=p.xpoints[i],b=p.ypoints[i];
            if(!Float.isFinite(a)||!Float.isFinite(b))return t("Coordenada não finita","Non-finite coordinate");
            if(a<0||b<0||a>width||b>height)return t("Vértice fora da imagem","Vertex outside image")+" ("+a+", "+b+")";
            if(n>0&&a==x[n-1]&&b==y[n-1])continue;
            x[n]=a;y[n++]=b;
        }
        if(n>1&&x[0]==x[n-1]&&y[0]==y[n-1])n--;
        if(n<3)return t("Contorno degenerado","Degenerate outline");
        Area region=new Area(new ShapeRoi(roi).getShape());
        if(region.isEmpty())return t("Área vazia","Empty area");
        if(!region.isSingular())return t("Múltiplos subcaminhos ou buracos","Multiple subpaths or holes");
        double area=0;
        for(int i=0;i<n;i++){
            int j=(i+1)%n,k=(j+1)%n;
            double dx=x[j]-x[i],dy=y[j]-y[i],ex=x[k]-x[j],ey=y[k]-y[j];
            if(cross(dx,dy,ex,ey)==0&&dx*ex+dy*ey<0)return t("Arestas sobrepostas","Overlapping edges");
            area+=(double)x[i]*y[j]-(double)y[i]*x[j];
            for(int a=i+2;a<n;a++){
                int b=(a+1)%n;
                if(b==i)continue;
                if(Line2D.linesIntersect(x[i],y[i],x[j],y[j],x[a],y[a],x[b],y[b]))
                    return t("Auto-interseção do contorno","Self-intersecting outline");
            }
        }
        if(area==0)return t("Vértices colineares ou área nula","Collinear vertices or zero area");
        if(!(pixelArea(roi)>0))return t("Interior raster vazio","Empty raster interior");
        return null;
    }

    static double pixelArea(Roi roi){
        ImageProcessor mask=roi.getMask();
        Rectangle bounds=roi.getBounds();
        return mask==null?(double)bounds.width*bounds.height:mask.getHistogram()[255];
    }

    static OutlineMeasurements resolve(Roi roi,double[] axis,double[] width,
                                       double imageWidth,double imageHeight,double scale){
        double[] values=missing(4),lines=missing(10);
        String geometry=geometryIssue(roi,imageWidth,imageHeight);
        if(geometry!=null)return new OutlineMeasurements(geometry,null,values,lines);
        if(ReportStats.valid(scale)){
            values[0]=positive(pixelArea(roi)*scale*scale);
            Roi detached=(Roi)roi.clone();detached.setImage(null);
            values[1]=positive(detached.getLength()*scale);
        }
        if(!guideValid(axis))return new OutlineMeasurements(null,
                t("Eixo longitudinal inválido","Invalid longitudinal axis"),values,lines);
        HeadChords chords=new HeadChords(roi);
        FloatPolygon polygon=roi.getFloatPolygon();
        double[] longitudinal;
        try{longitudinal=chords.measure(axis,null);}
        catch(IllegalArgumentException invalid){
            return new OutlineMeasurements(null,t("Comprimento indisponível","Length unavailable"),values,lines);
        }
        if(!continuous(polygon,longitudinal,0,longitudinal[8]))
            return new OutlineMeasurements(null,t("Corda longitudinal inválida","Invalid longitudinal chord"),values,lines);
        System.arraycopy(longitudinal,0,lines,0,4);
        lines[8]=longitudinal[8];
        values[2]=positive(longitudinal[8]*scale);
        if(!guideValid(width))return new OutlineMeasurements(null,
                t("Guia da largura inválida","Invalid width guide"),values,lines);
        try{
            double[] transverse=width==null?longitudinal:chords.measure(axis,width);
            if(continuous(polygon,transverse,4,transverse[9])){
                System.arraycopy(transverse,4,lines,4,4);
                lines[9]=transverse[9];values[3]=positive(transverse[9]*scale);
                return new OutlineMeasurements(null,null,values,lines);
            }
        }catch(IllegalArgumentException invalid){/* length remains available */}
        return new OutlineMeasurements(null,t("Largura indisponível","Width unavailable"),values,lines);
    }

    private static double positive(double v){return ReportStats.valid(v)?v:Double.NaN;}

    // Verify all open intervals between intersections, using the same
    // boundary convention and epsilon as the chord implementation.
    private static boolean continuous(FloatPolygon p,double[] line,int start,double length){
        if(!Double.isFinite(length)||length<=HeadChords.EPS)return false;
        for(int i=start;i<start+4;i++)if(!Double.isFinite(line[i]))return false;
        double x=line[start],y=line[start+1],dx=line[start+2]-x,dy=line[start+3]-y;
        double eps=HeadChords.EPS/length;
        double[] cuts=new double[2+2*p.npoints];int n=0;
        cuts[n++]=0;cuts[n++]=1;
        for(int i=0,j=p.npoints-1;i<p.npoints;j=i++){
            double ax=p.xpoints[j]-x,ay=p.ypoints[j]-y,bx=p.xpoints[i]-x,by=p.ypoints[i]-y;
            double s=cross(dx,dy,ax,ay)/length,t=cross(dx,dy,bx,by)/length;
            if(Math.abs(s)<=HeadChords.EPS){
                double a=(ax*dx+ay*dy)/(length*length);if(a>0&&a<1)cuts[n++]=a;
            }
            if((s < -HeadChords.EPS && t > HeadChords.EPS)||(s > HeadChords.EPS && t < -HeadChords.EPS)){
                double f=s/(s-t);
                double a=((ax+f*(bx-ax))*dx+(ay+f*(by-ay))*dy)/(length*length);
                if(a>0&&a<1)cuts[n++]=a;
            }
        }
        Arrays.sort(cuts,0,n);
        for(int i=1;i<n;i++)if(cuts[i]-cuts[i-1]>eps){
            double at=(cuts[i]+cuts[i-1])*.5;
            if(!Sperm_Morphometry.inside(p,x+at*dx,y+at*dy))return false;
        }
        return true;
    }
}
