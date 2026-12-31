package spermtracej.v088test;

/** Dimensionless geometry rules; the stain profile supplies the candidate pixels. */
enum HeadGeometry {
    OVAL, ROUND, ELONGATED, MANUAL, OVAL_ALTERNATIVE;

    static HeadGeometry select(String shape, boolean filiform, boolean alternative) {
        if ("ovalada".equals(shape)) return OVAL;
        if ("arredondada".equals(shape)) return ROUND;
        if ("alongada".equals(shape) && !filiform) return ELONGATED;
        return alternative ? OVAL_ALTERNATIVE : MANUAL;
    }

    String label(boolean en) {
        switch(this){
        case OVAL:return en?"Oval strategy":"Estratégia oval";
        case ROUND:return en?"Round (experimental)":"Arredondada (experimental)";
        case ELONGATED:return en?"Elongated (experimental)":"Alongada (experimental)";
        case OVAL_ALTERNATIVE:return en?"Alternative oval (experimental)":"Oval alternativa (experimental)";
        default:return en?"Specific strategy unavailable · manual tracing":"Estratégia específica indisponível · delimitação manual";
        }
    }

    // Cross sections on the candidate's principal axis estimate taper and trim thin terminal extensions.
    static double[] elongated(int[] pixels,int count,int width,double cx,double cy,double angle,double major,double minor){
        int bins=12;
        double cos=Math.cos(angle),sin=Math.sin(angle);
        double[] lo=new double[bins],hi=new double[bins];
        java.util.Arrays.fill(lo,Double.POSITIVE_INFINITY);java.util.Arrays.fill(hi,Double.NEGATIVE_INFINITY);
        for(int i=0;i<count;i++){
            double x=pixels[i]%width-cx,y=pixels[i]/width-cy;
            int b=Math.max(0,Math.min(bins-1,(int)((x*cos+y*sin+major/2)*bins/major)));
            double v=-x*sin+y*cos;lo[b]=Math.min(lo[b],v);hi[b]=Math.max(hi[b],v);
        }
        double max=0;for(int i=0;i<bins;i++)max=Math.max(max,hi[i]-lo[i]+1);
        int first=0,last=bins-1;
        while(first<bins/2 && hi[first]-lo[first]+1<.25*max)first++;
        while(last>bins/2 && hi[last]-lo[last]+1<.25*max)last--;
        double front=Math.max(1,hi[first+1]-lo[first+1]+1),back=Math.max(1,hi[last-1]-lo[last-1]+1);
        return new double[]{major*(last-first+1)/bins,Math.min(minor,max),major*(first+last+1-bins)/(2*bins),Math.max(-.35,Math.min(.35,(back-front)/(front+back)))};
    }
}
