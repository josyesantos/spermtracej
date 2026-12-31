package spermtracej.v088test;

import ij.gui.Roi;
import ij.process.FloatPolygon;
import java.util.Arrays;

/** Longest continuous chords of a simple area polygon, in its own subpixel coordinates. */
final class HeadChords {
    static final double EPS=1e-7;
    private final FloatPolygon p;
    HeadChords(Roi roi){p=roi.getFloatPolygon();}
    static double span(double[] l){return Math.hypot(l[2]-l[0],l[3]-l[1]);}
    static double[] xy(double s,double t,double ux,double uy){
        return new double[]{s*ux-t*uy,s*uy+t*ux};
    }
    // Direction (ux,uy); signed perpendicular distance t. Merge adjacent inside intervals,
    // including collinear boundary edges, but never join two runs separated by background.
    double[] slice(double ux,double uy,double t){
        int n=p.npoints,count=0;double[] cuts=new double[n*2];
        for(int i=0,j=n-1;i<n;j=i++){
            double a=p.xpoints[j],b=p.ypoints[j],c=p.xpoints[i],d=p.ypoints[i];
            double t0=-uy*a+ux*b-t,t1=-uy*c+ux*d-t;
            if(Math.abs(t0)<EPS)cuts[count++]=ux*a+uy*b;
            if((t0 < -EPS && t1 > EPS)||(t0 > EPS && t1 < -EPS)){
                double f=t0/(t0-t1);cuts[count++]=ux*(a+f*(c-a))+uy*(b+f*(d-b));
            }
        }
        Arrays.sort(cuts,0,count);double start=Double.NaN,longest=0;
        double[] best=null;
        for(int i=1;i<count;i++){
            double a=cuts[i-1],b=cuts[i];if(b-a<EPS)continue;
            double[] m=xy((a+b)*.5,t,ux,uy);
            if(!Sperm_Morphometry.inside(p,m[0],m[1])){start=Double.NaN;continue;}
            if(Double.isNaN(start))start=a;
            if(b-start>longest){
                longest=b-start;double[] lo=xy(start,t,ux,uy),hi=xy(b,t,ux,uy);
                best=new double[]{lo[0],lo[1],hi[0],hi[1]};
            }
        }
        return best;
    }
    double[] parallel(double ux,double uy,double preferred){
        // Between consecutive vertex projections, each chord span varies linearly.
        double[] best=null;double bestDistance=Double.POSITIVE_INFINITY;
        for(int i=-1;i<p.npoints;i++){
            double t=i<0?preferred:-uy*p.xpoints[i]+ux*p.ypoints[i];
            double[] l=slice(ux,uy,t);if(l==null)continue;
            double distance=Math.abs(t-preferred);
            if(best==null||span(l)>span(best)+EPS||(Math.abs(span(l)-span(best))<=EPS&&distance<bestDistance)){
                best=l;bestDistance=distance;
            }
        }
        return best;
    }
    double[] diameter(){
        int n=p.npoints,ii=0,jj=0;double far=0;
        for(int i=0;i<n;i++)for(int j=0;j<i;j++){
            double len=Math.hypot(p.xpoints[i]-p.xpoints[j],p.ypoints[i]-p.ypoints[j]);
            if(len>far){far=len;ii=i;jj=j;}
        }
        if(far<EPS)throw new IllegalArgumentException(UiText.get("Contorno insuficiente"));
        double ux=(p.xpoints[ii]-p.xpoints[jj])/far,uy=(p.ypoints[ii]-p.ypoints[jj])/far;
        double[] best=slice(ux,uy,-uy*p.xpoints[ii]+ux*p.ypoints[ii]);
        if(best!=null&&span(best)>=far-EPS)return best;
        // A farthest pair can cross a notch. Also consider extended lines through vertex pairs.
        for(int i=0;i<n;i++)for(int j=0;j<i;j++){
            double dx=p.xpoints[i]-p.xpoints[j],dy=p.ypoints[i]-p.ypoints[j],len=Math.hypot(dx,dy);
            if(len<EPS)continue;ux=dx/len;uy=dy/len;
            double[] l=slice(ux,uy,-uy*p.xpoints[i]+ux*p.ypoints[i]);
            if(l!=null&&(best==null||span(l)>span(best)))best=l;
        }
        return best;
    }
    double[] measure(double[] axis,double[] width){
        double[] l;
        if(axis==null)l=diameter();
        else{
            double len=span(axis);if(!(len>EPS))throw new IllegalArgumentException(UiText.get("Comprimento nulo"));
            double ux=(axis[2]-axis[0])/len,uy=(axis[3]-axis[1])/len;
            l=parallel(ux,uy,-uy*(axis[0]+axis[2])/2+ux*(axis[1]+axis[3])/2);
        }
        if(l==null)throw new IllegalArgumentException(UiText.get("Contorno insuficiente"));
        double len=span(l),ux=(l[2]-l[0])/len,uy=(l[3]-l[1])/len;
        double[] guide=width==null?l:width;
        double t=-(ux*(guide[0]+guide[2])+uy*(guide[1]+guide[3]))/2;
        double[] w=parallel(-uy,ux,t);
        if(w==null)throw new IllegalArgumentException(UiText.get("Não foi possível obter a largura perpendicular"));
        return new double[]{l[0],l[1],l[2],l[3],w[0],w[1],w[2],w[3],len,span(w)};
    }
}
