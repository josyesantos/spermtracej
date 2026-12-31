package spermtracej.v088test;

import ij.ImagePlus;
import ij.gui.*;
import ij.process.*;
import java.util.*;
import static spermtracej.v088test.PortableProjects.t;
import static spermtracej.v088test.Sperm_Morphometry.*;
import spermtracej.v088test.DetectionProfiles.Parameters;

/** C8: local multiscale proposals. No dimensional correction pass. */
final class AssistedEdge {
    static void need(boolean ok,String pt,String en){if(!ok)throw new ProposalException(t(pt,en));}
    static boolean technical(Parameters p){
        for(String k:Parameters.defaultValues().keySet())if(!Double.isFinite(p.get(k))||!p.v.containsKey(k))return false;
        for(String k:new String[]{"window.radius.px","background.inner_radius.px","core.radius.px","component.min_pixels","background.min_samples","background.min_sector_samples","threshold.fraction","mask.radius.px","contrast.min","search.offset.step.px","sensitivity.shift.px","ellipse.min_minor.px","ellipse.max_major.px","ellipse.variance_floor","background.sector_variance_span","score.dark_scale"})
            if(p.get(k)<=0)return false;
        double hi=p.get("search.offset.max.px"),lo=p.get("search.offset.min.px");
        for(String k:p.v.keySet())if(k.endsWith(".px")&&Math.abs(p.get(k))>512)return false;
        return p.get("background.inner_radius.px")<p.get("background.outer_radius.px")&&p.get("background.outer_radius.px")<=p.get("window.radius.px")
            &&p.get("background.sectors")>=1&&p.get("background.sectors")<=256&&p.get("background.smoothing.radius.sectors")>=0
            &&p.get("background.smoothing.radius.sectors")<p.get("background.sectors")&&p.get("threshold.fraction")<1
            &&p.get("mask.radius.px")<p.get("window.radius.px")&&p.get("gaussian.sigma.px")>=0
            &&p.get("morphology.open.radius.px")>=0&&p.get("morphology.close.radius.px")>=0
            &&p.get("morphology.open.radius.px")<=12&&p.get("morphology.close.radius.px")<=12
            &&p.get("contour.angles")>=8&&p.get("contour.angles")<=360&&hi>lo&&(hi-lo)/p.get("search.offset.step.px")<=64;
    }
    static Roi propose(ImagePlus image,double x,double y,double scale,Parameters p){
        Properties spec=Guidance.read(p.guidance);
        need(technical(p)&&Guidance.digest(p).equals(spec.getProperty("parameters")),"Parâmetros técnicos inválidos.","Invalid technical settings.");
        int g=(int)p.get("geometry.v1");
        need(g>=0&&g<HeadGeometry.values().length&&g!=HeadGeometry.MANUAL.ordinal()&&HeadGeometry.values()[g].name().equals(spec.getProperty("strategy")),"Morfotipo incompatível.","Incompatible head shape.");
        need(scale>0&&Double.isFinite(scale)&&image.getBitDepth()==24&&image.getStackSize()==1&&x>=0&&y>=0&&x<image.getWidth()&&y<image.getHeight(),"Confira imagem, clique e calibração.","Check image, click and calibration.");
        List<Double> spans=new ArrayList<>();
        for(String key:ReferenceStore.measures)if(spec.containsKey(key)){
            double v=Double.parseDouble(spec.getProperty(key));
            spans.add((key.startsWith("area")?Math.sqrt(4*v/Math.PI):key.startsWith("perimeter")?v/Math.PI:v)/scale);
        }
        Set<Double> factors=new LinkedHashSet<>();factors.add(1.);
        if(!spans.isEmpty())factors.add(Math.max(.75,Math.min(4.,median(spans)/(p.get("mask.radius.px")*.8))));
        factors.add(2.);factors.add(3.);
        Roi best=null;double top=-Double.MAX_VALUE;ProposalException failure=null;boolean boundary=false;
        for(double factor:factors){
            try{
                Roi r=candidate(image,x,y,p,factor);
                boundary=true;
                double quality=evidence(image,r,x,y,p);
                double cost=0;
                if(!spans.isEmpty()){
                    double[] d=dimensions(r,null);
                    double[] sizes={r.getContainedPoints().length*scale*scale,r.getLength()*scale,d[8]*scale,d[9]*scale};
                    int j=0;
                    for(String key:ReferenceStore.measures){
                        if(spec.containsKey(key)){
                            double v=Double.parseDouble(spec.getProperty(key));
                            cost+=Math.abs(sizes[j]-v)/(sizes[j]+v);
                        }j++;
                    }
                }
                double score=quality-.15*cost/Math.max(1,spans.size());
                if(score>top){top=score;best=r;}
            }catch(ProposalException e){if(failure==null)failure=e;}
        }
        if(best==null&&!boundary&&failure!=null)throw failure;
        need(best!=null,"Borda incompleta, cortada ou com possível junção de objetos.","Incomplete, clipped or possibly merged boundary.");
        return g==HeadGeometry.OVAL.ordinal()&&"mean-v2".equals(spec.getProperty("algorithm"))?refine(image,best,x,y,p):best;
    }
    // Estimate a thick interior centre. No species, phase or training-set constants.
    static Roi refine(ImagePlus im,Roi base,double x,double y,Parameters p){
        double r=Math.sqrt(polygonArea(base)/Math.PI);
        if(r<10||r>200)return base;
        FloatPolygon a=base.getFloatPolygon();
        double cx=x,cy=y,best=0;
        for(int i=-12;i<=12;i++)for(int j=-12;j<=12;j++){
            double u=x+i*r/12,v=y+j*r/12;
            if(!base.contains((int)u,(int)v))continue;
            double d=Double.MAX_VALUE;
            for(int k=0;k<a.npoints;k++){
                double dx=u-a.xpoints[k],dy=v-a.ypoints[k];
                d=Math.min(d,dx*dx+dy*dy);
            }
            // Prefer the closer of similarly thick regions.
            double score=Math.sqrt(d)-.05*Math.hypot(u-x,v-y);
            if(score>best){best=score;cx=u;cy=v;}
        }
        if(best<r*.5)return base;
        int n=96; // Sampling in angle is independent of the original vertex count.
        double[] rad=new double[n],dx=new double[n],dy=new double[n],edge=new double[n];
        double core=signal(im,cx,cy,r*.18);
        if(core<2*p.get("contrast.min"))return base;
        for(int i=0;i<n;i++){
            dx[i]=Math.cos(i*2*Math.PI/n);dy[i]=Math.sin(i*2*Math.PI/n);
            double d=0;
            while(d<3*r&&base.contains((int)(cx+d*dx[i]),(int)(cy+d*dy[i])))d+=.5;
            rad[i]=d-.25;
            double q=best*.6;
            while(q<2.5*r&&signal(im,cx+q*dx[i],cy+q*dy[i],r*.065)>core*.5)q+=.5;
            edge[i]=q-.25;
        }
        // Limit asymmetric extensions near a continuous stain bridge.
        // Strong chroma permits a local half-height correction at full resolution.
        double[] out=new double[n];boolean change=false;
        for(int i=0;i<n;i++){
            double side=(rad[(i+16)%n]+rad[(i+n-16)%n])*.5;
            double cap=Math.max(best*1.12,Math.min(side*1.32,rad[(i+n/2)%n]*1.1));
            double v=rad[i];
            boolean bridge=false;
            for(int j=-6;j<=6;j++){int k=(i+j+n)%n;if(edge[k]>rad[k]+.4*r)bridge=true;}
            if(bridge&&core<=60)cap=Math.min(cap,Math.max(best*1.08,side*1.14));
            // Follow a local pink-to-violet transition near the estimated neck.
            // A violet region alone is insufficient to shorten a pole.
            if(bridge&&core<=60&&v>cap){
                for(double q=cap;q<=Math.min(v,cap+r*.32);q+=1){
                    double u=cx+q*dx[i],w=cy+q*dy[i];
                    if(redBlue(im,u,w,r*.06)<0&&redBlue(im,u-r*.16*dx[i],w-r*.16*dy[i],r*.06)>core*.15
                        &&redBlue(im,u+r*.1*dx[i],w+r*.1*dy[i],r*.06)<-core*.1){
                        cap=q;break;
                    }
                }
            }
            if(v>cap&&(v>side*1.8||bridge)){v=cap;change=true;}
            if(core>60&&edge[i]<v+r*.2&&edge[i]>v-r*.2){v=edge[i];change=true;}
            out[i]=v;
        }
        if(!change)return base;
        if(core<=60)for(int i=0;i<n;i++)if(out[i]==rad[i]&&edge[i]>rad[i]&&edge[i]<rad[i]+.22*r)out[i]+=.45*(edge[i]-rad[i]);
        FloatPolygon b=new FloatPolygon();
        for(int i=0;i<n;i++){
            double v=0;
            for(int j=-3;j<=3;j++)v+=out[(i+j+n)%n]/7;
            b.addPoint(cx+v*dx[i],cy+v*dy[i]);
        }
        Roi candidate=new PolygonRoi(b,Roi.POLYGON);
        if(!candidate.contains((int)x,(int)y)||candidate.getBounds().x<1||candidate.getBounds().y<1||candidate.getBounds().getMaxX()>=im.getWidth()-1||candidate.getBounds().getMaxY()>=im.getHeight()-1)return base;
        return candidate;
    }
    static double redBlue(ImagePlus im,double x,double y,double h){
        double sum=0;
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
            int c=im.getProcessor().getPixel((int)(x+i*h),(int)(y+j*h));
            sum+=((c>>16)&255)-(c&255);
        }
        return sum/9;
    }
    static double signal(ImagePlus im,double x,double y,double h){
        double sum=0;
        for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)sum+=pink(im,x+i*h,y+j*h);
        return sum/9;
    }
    static Roi candidate(ImagePlus im,double x,double y,Parameters p,double f){
        if(f==1)return firstEdge(im,x,y,p);
        int w=(int)Math.round(p.get("window.radius.px"));
        int cx=(int)Math.min(w,Math.floor(x/f)),cy=(int)Math.min(w,Math.floor(y/f));
        int width=cx+1+(int)Math.min(w,Math.floor((im.getWidth()-1-x)/f));
        int height=cy+1+(int)Math.min(w,Math.floor((im.getHeight()-1-y)/f));
        ColorProcessor cp=new ColorProcessor(width,height);
        for(int j=0;j<height;j++)for(int i=0;i<width;i++)
            cp.putPixel(i,j,im.getProcessor().getPixel((int)Math.round(x+(i-cx)*f),(int)Math.round(y+(j-cy)*f)));
        FloatPolygon poly=firstEdge(new ImagePlus("local",cp),cx,cy,p).getFloatPolygon();
        for(int i=0;i<poly.npoints;i++){
            poly.xpoints[i]=(float)(x+.5+(poly.xpoints[i]-cx-.5)*f);
            poly.ypoints[i]=(float)(y+.5+(poly.ypoints[i]-cy-.5)*f);
        }
        return new PolygonRoi(poly,Roi.POLYGON);
    }
    private static double pink(ImagePlus im,double x,double y){
        int c=im.getProcessor().getPixel((int)Math.floor(x),(int)Math.floor(y));
        return ((c>>16)&255)*.7+(c&255)*.3-((c>>8)&255);
    }
    static double evidence(ImagePlus im,Roi r,double x,double y,Parameters p){
        FloatPolygon poly=r.getFloatPolygon();int n=poly.npoints;
        need(r.isArea()&&n>=8&&polygonArea(r)>0&&r.contains((int)x,(int)y),"Clique fora do contorno.","Click outside the outline.");
        double cx=0,cy=0;
        for(int i=0;i<n;i++){
            double a=poly.xpoints[i],b=poly.ypoints[i];
            need(a>=1&&b>=1&&a<im.getWidth()-1&&b<im.getHeight()-1,"Contorno cortado.","Clipped outline.");
            cx+=a;cy+=b;
        }
        cx/=n;cy/=n;int ok=0,run=0,longest=0;
        double radius=Math.sqrt(polygonArea(r)/Math.PI);
        for(int i=0;i<2*n;i++){
            double dx=poly.xpoints[i%n]-cx,dy=poly.ypoints[i%n]-cy;
            double z=Math.hypot(dx,dy),step=Math.max(2,radius*.16)/z;
            double ox=cx+dx*(1+step),oy=cy+dy*(1+step);
            boolean edge=ox>=0&&oy>=0&&ox<im.getWidth()&&oy<im.getHeight()
                &&pink(im,cx+dx*(1-step),cy+dy*(1-step))-pink(im,ox,oy)>=p.get("contrast.min");
            if(edge){if(i<n)ok++;run=0;}else longest=Math.max(longest,++run);
        }
        need(Math.hypot(r.getBounds().getCenterX()-x,r.getBounds().getCenterY()-y)<.5*radius&&ok>=.75*n&&longest<=.14*n&&Math.hypot(cx-x,cy-y)<.48*radius,
            "Borda ambígua ou objetos adjacentes.","Ambiguous boundary or adjacent objects.");
        return (double)ok/n-.1*Math.hypot(cx-x,cy-y)/radius;
    }
}
