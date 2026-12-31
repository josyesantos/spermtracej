package spermtracej.v088test;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import javax.imageio.ImageIO;

final class PluginWindowIcon {
    static void apply(Window window){
        ArrayList<Image> images=new ArrayList<>();
        for(int size:new int[]{16,24,32,48,64,128}){
            try(InputStream in=PluginWindowIcon.class.getResourceAsStream("/brand/window_"+size+".png")){
                if(in!=null)images.add(ImageIO.read(in));
            }catch(IOException ignored){}
        }
        if(!images.isEmpty())window.setIconImages(images);
    }
}
