package spermtracej.v088test;

import ij.gui.ImageRoi;
import ij.gui.Overlay;
import ij.gui.Roi;
import ij.process.ColorProcessor;
import ij.process.ImageProcessor;
import ij.measure.Calibration;
import ij.ImagePlus;
import java.awt.image.BufferedImage;

/** Display-only RGB layer below the user's annotations. */
final class ColorPreview {
    private ImagePlus owner;
    private ImageRoi layer;
    private boolean hadOverlay,wasHidden;
    int brightness, contrast, saturation;

    private static int limit(int value,int low,int high){return Math.max(low,Math.min(high,value));}
    void adjust(ImagePlus image,int channel,int direction){
        set(image,channel,amount(image,channel)+direction*(channel==0?5:10));
    }
    void set(ImagePlus image,int channel,int amount){
        if(image!=owner)reset();
        if(channel==0)brightness=limit(amount,-100,100);
        if(channel==1)contrast=limit(amount,-90,200);
        if(channel==2)saturation=limit(amount,-100,200);
        render(image);
    }
    private static int light(int rgb){
        return (54*((rgb>>16)&255)+183*((rgb>>8)&255)+19*(rgb&255)+128)>>8;
    }
    private static int percentile(int[] histogram,int count,double fraction){
        int target=Math.max(1,(int)Math.ceil(fraction*count)),sum=0;
        for(int i=0;i<histogram.length;i++){sum+=histogram[i];if(sum>=target)return i;}
        return 255;
    }
    void auto(ImagePlus image){
        if(image!=owner)reset();
        apply(image,automatic(image));
    }
    void apply(ImagePlus image,int[] values){
        if(owner!=image)reset();brightness=values[0];contrast=values[1];saturation=values[2];render(image);
    }
    static int[] automatic(ImagePlus image){
        if(image==null||image.getBitDepth()!=24||image.getStackSize()!=1)throw new IllegalArgumentException("RGB");
        int[] pixels=(int[])image.getProcessor().getPixels();
        int[] lum=new int[256],chroma=new int[256];
        for(int rgb:pixels){
            int r=(rgb>>16)&255,g=(rgb>>8)&255,b=rgb&255;
            lum[light(rgb)]++;
            chroma[Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))]++;
        }
        int low=percentile(lum,pixels.length,.01),high=percentile(lum,pixels.length,.99);
        // Limit amplification on very uniform photographs.
        double gain=high-low<8?1:Math.min(1.8,240.0/(high-low));
        int contrast=(int)Math.round(100*(gain-1));
        int brightness=high-low<8?0:limit((int)Math.round((127.5-(high+low)/2.0)*gain*100/255),-60,60);
        int colorSpread=percentile(chroma,pixels.length,.95);
        int saturation=colorSpread==0?0:limit((int)Math.round(100*(48.0/colorSpread-1)),-15,25);
        return new int[]{brightness,contrast,saturation};
    }
    private int value(double channel,double luminance){
        double colorful=luminance+(channel-luminance)*(1+saturation/100.0);
        return limit((int)Math.round((colorful-127.5)*(1+contrast/100.0)+127.5+2.55*brightness),0,255);
    }
    ImagePlus correctedCopy(ImagePlus image){
        if(image==null||image!=owner||image.getBitDepth()!=24||brightness==0&&contrast==0&&saturation==0)return image;
        int[] original=(int[])image.getProcessor().getPixels();
        int[] result=correctedPixels(original);
        ImageProcessor processor=new ColorProcessor(image.getWidth(),image.getHeight(),result);
        ImagePlus copy=new ImagePlus(image.getTitle(),processor);
        Calibration calibration=image.getCalibration().copy();
        copy.setIgnoreGlobalCalibration(true);copy.setCalibration(calibration);
        return copy;
    }
    private int[] correctedPixels(int[] original){
        int[] result=new int[original.length];
        for(int i=0;i<result.length;i++){
            int rgb=original[i],l=light(rgb);
            result[i]=0xff000000|(value((rgb>>16)&255,l)<<16)|(value((rgb>>8)&255,l)<<8)|value(rgb&255,l);
        }
        return result;
    }
    private void render(ImagePlus image){
        if(brightness==0&&contrast==0&&saturation==0){reset();return;}
        int[] original=(int[])image.getProcessor().getPixels(),result=correctedPixels(original);
        BufferedImage view=new ColorProcessor(image.getWidth(),image.getHeight(),result).getBufferedImage();
        ImageRoi next=new ImageRoi(0,0,view){
            private static final long serialVersionUID=1L;
            @Override public boolean contains(int x,int y){return false;}
        };
        next.setName("ASMA_ColorPreview");
        Overlay overlay=image.getOverlay();
        if(owner==null){hadOverlay=overlay!=null;wasHidden=image.getHideOverlay();}
        if(overlay==null)overlay=new Overlay();
        Roi[] annotations=overlay.toArray();
        overlay.clear();overlay.add(next);
        for(Roi annotation:annotations)if(annotation!=layer)overlay.add(annotation);
        owner=image;layer=next;image.setOverlay(overlay);
    }
    void reset(){
        if(owner!=null){
            Overlay overlay=owner.getOverlay();
            if(overlay!=null){
                for(int i=overlay.size()-1;i>=0;i--)if(overlay.get(i)==layer)overlay.remove(i);
                owner.setOverlay(overlay.size()==0&&!hadOverlay?null:overlay);
                if(wasHidden)owner.setHideOverlay(true);
            }
        }
        owner=null;layer=null;brightness=contrast=saturation=0;
    }
    void leave(ImagePlus image){if(image==owner)reset();}
    int amount(ImagePlus image,int channel){
        if(image!=owner)return 0;
        return channel==0?brightness:channel==1?contrast:saturation;
    }
}
