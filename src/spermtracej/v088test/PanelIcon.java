package spermtracej.v088test;

import javax.swing.Icon;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/** Monochrome line icons, rendered at the display's native scale. */
final class PanelIcon implements Icon {
    private final String key;
    private final BufferedImage bitmap;
    private final int size;
    private BufferedImage tintedCache;
    private int tintedColor=0;
    private static final Map<String,String> ASSETS=assetNames();
    private static Map<String,String> assetNames(){
        Map<String,String> m=new HashMap<String,String>();
        m.put("profile-species-new","perfil-especie-novo");m.put("profile-stain-new","perfil-coloracao-novo");m.put("profile-combined-new","perfil-combinado-novo");m.put("profile-duplicate","perfil-duplicar");m.put("profile-save-version","perfil-salvar-versao");m.put("profile-restore-version","perfil-restaurar-versao");m.put("taxonomic","classificacao-taxonomica");m.put("morphology","morfologia-espermatica");m.put("reference-profile","perfil-referencia");m.put("sun","brilho");m.put("contrast","contraste");m.put("saturation","gota");m.put("auto","automatico");m.put("original","original");m.put("restore","restaurar-cinza");m.put("close","fechar");m.put("appearance-drawer","temas-seletor");
        m.put("folder","projeto-pasta");m.put("open","abrir-projeto");m.put("file-open","abrir-projeto");m.put("file-plus","novo-projeto");m.put("save","salvar");m.put("save-as","salvar-como");m.put("copy","salvar-copia");m.put("table","planilha");m.put("image","imagem");
        m.put("plus","zoom-mais");m.put("minus","zoom-menos");m.put("less","zoom-menos");m.put("more","zoom-mais");m.put("fit","ajustar-tela");m.put("expand","expandir");m.put("pointer","cursor");m.put("up","chevron-cima");m.put("down","chevron-baixo");m.put("pan-left","navegar-esquerda");m.put("pan-right","navegar-direita");m.put("center","centralizar");
        m.put("gallery","lote");m.put("sliders","cor");m.put("head","nova-cabeca");m.put("pencil","desenhar-cabeca");m.put("review","revisao-celulas");m.put("edit","editar-contorno");m.put("length","ajustar-comprimento");m.put("width","ajustar-largura");m.put("axis","ajustar-comprimento");m.put("lines","mostrar-linhas");m.put("eye","mostrar-contorno");m.put("eye-off","ocultar-contorno");m.put("ruler","calibracao");m.put("scale","calibracao");m.put("pixel","calibracao-manual");m.put("roi","camadas");m.put("discard","excluir");m.put("accept","aceitar");m.put("left","imagem-anterior");m.put("right","imagem-posterior");m.put("undo","desfazer");m.put("redo","refazer");m.put("guidance","proximo-passo");m.put("info","informacoes");m.put("font-more","aumentar-texto");m.put("font-less","diminuir-texto");m.put("moon","tema-escuro");m.put("bug","configuracoes");m.put("language","idioma");
        return m;
    }
    PanelIcon(String key){
        this.key=key;boolean dark=ij.Prefs.get("asma.sperm.night",false);String asset=ASSETS.containsKey(key)?ASSETS.get(key):key;
        int fontDelta=Math.max(-2,Math.min(4,(int)ij.Prefs.get("asma.sperm.fontDelta",0)));
        double dpi=1.0;try{dpi=Toolkit.getDefaultToolkit().getScreenResolution()/96.0;}catch(Exception ignored){}
        size=key.equals("lucide/user-round")?16:Math.max(20,Math.min(27,(int)Math.round((21+fontDelta)*dpi)));
        if(key.startsWith("lucide/")){
            try(java.io.InputStream in=PanelIcon.class.getResourceAsStream("/"+key+".png")){
                if(in==null)throw new IllegalStateException("Missing artwork: "+key);
                bitmap=ImageIO.read(in);
            }catch(java.io.IOException ex){throw new IllegalStateException(key,ex);}
            return;
        }
        String theme=dark?"dark":"light";String resource="/icons/compact/"+theme+"/"+asset+"_32px.png";
        BufferedImage found=null;
        if(key.startsWith("profile-")||"taxonomic".equals(key)||"morphology".equals(key)||"reference-profile".equals(key)){resource="/icons/approved/"+(dark?"dark":"light")+"/"+asset+"_24px.png";try(java.io.InputStream in=PanelIcon.class.getResourceAsStream(resource)){if(in!=null)found=ImageIO.read(in);}catch(Exception ignored){}}
        if("proximo-passo".equals(key))found=null;
        if("original".equals(key)||"mostrar-contorno".equals(key)||"ocultar-contorno".equals(key)){
            resource="/icons/"+theme+"/"+asset+"_48.png";
            try(java.io.InputStream in=PanelIcon.class.getResourceAsStream(resource)){if(in!=null)found=ImageIO.read(in);}catch(Exception ignored){}
        }
        if(found==null&& !"proximo-passo".equals(key))try(java.io.InputStream in=PanelIcon.class.getResourceAsStream(resource)){if(in!=null)found=ImageIO.read(in);}catch(Exception ignored){}
        if(found==null&& !"proximo-passo".equals(key)){resource="/icons/"+theme+"/"+asset+"_48.png";try(java.io.InputStream in=PanelIcon.class.getResourceAsStream(resource)){if(in!=null)found=ImageIO.read(in);}catch(Exception ignored){}}
        bitmap=found;
    }
    public int getIconWidth(){return bitmap!=null?size:("proximo-passo".equals(key)?Math.max(22,size):20);}
    public int getIconHeight(){return getIconWidth();}
    public void paintIcon(Component component,Graphics graphics,int x,int y){
        Graphics2D g=(Graphics2D)graphics.create();g.translate(x,y);g.setColor(component.getForeground());if(!component.isEnabled())g.setComposite(AlphaComposite.SrcOver.derive(.38f));
        if(bitmap!=null){
            int rgb=component.getForeground().getRGB()&0x00ffffff;
            if(tintedCache==null||rgb!=tintedColor){tintedCache=new BufferedImage(bitmap.getWidth(),bitmap.getHeight(),BufferedImage.TYPE_INT_ARGB);tintedColor=rgb;
                for(int yy=0;yy<bitmap.getHeight();yy++)for(int xx=0;xx<bitmap.getWidth();xx++){int px=bitmap.getRGB(xx,yy),alpha=(px>>>24)&255;tintedCache.setRGB(xx,yy,(alpha<<24)|rgb);}}
            if(key.startsWith("lucide/"))g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(tintedCache,0,0,size,size,null);g.dispose();return;
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch(key){
          case "collection-restore":
              // Folded document with a counterclockwise history arrow.
              Path2D sheet=new Path2D.Double();sheet.moveTo(3,17);sheet.lineTo(3,2);sheet.lineTo(11,2);
              sheet.lineTo(15,6);sheet.lineTo(11,6);sheet.lineTo(11,2);g.draw(sheet);
              g.drawArc(8,8,10,10,-80,290);path(g,7,10,7,14);path(g,7,14,11,14);
              path(g,13,10,13,13);path(g,13,13,15,14);break;
          case "proximo-passo":
              // Match the clear/dark SVG variants in resources/icons/next-step/.
              // Draw from its 24x24 viewBox so the stroke follows the active theme color.
              g.scale(getIconWidth()/24.0,getIconHeight()/24.0);
              g.drawOval(3,3,18,18);
              Path2D.Double nextArrow=new Path2D.Double();
              nextArrow.moveTo(8,12);nextArrow.lineTo(16,12);
              nextArrow.moveTo(12.8,8.8);nextArrow.lineTo(16,12);nextArrow.lineTo(12.8,15.2);
              g.draw(nextArrow);
              break;
          case "close":path(g,5,5,15,15);path(g,15,5,5,15);break;
          case "sliders":for(int y1:new int[]{5,10,15}){int knob=y1==10?13:7;path(g,2,y1,knob-3,y1);path(g,knob+3,y1,18,y1);g.drawOval(knob-2,y1-2,4,4);}break;
          case "image":g.drawRoundRect(2,3,16,14,2,2);g.drawOval(5,5,2,2);path(g,3,15,8,10,11,13,15,8,18,11);break;
          case "contrast":g.drawOval(3,3,14,14);g.fillArc(3,3,14,14,90,180);break;
          case "saturation":
              Path2D drop=new Path2D.Double();drop.moveTo(10,2);drop.curveTo(9,5,4,9,4,12);
              drop.curveTo(4,20,16,20,16,12);drop.curveTo(16,9,12,4,10,2);g.draw(drop);break;
          case "auto":path(g,3,17,12,8);path(g,10,8,12,10);path(g,15,1,15,7);path(g,12,4,18,4);break;
          case "original":case "restore":g.drawArc(4,4,12,12,48,300);path(g,3,4,3,9,8,9);break;
          case "folder": path(g,2,6,8,6,10,8,18,8,17,16,2,16,2,6);break;
          case "open":path(g,4,2,13,2,16,5,16,17,4,17,4,2);path(g,7,10,13,10,10,7);path(g,13,10,10,13);break;
          case "file-plus":path(g,5,2,13,2,17,6,17,18,5,18,5,2);path(g,13,2,13,6,17,6);path(g,10,10,10,16);path(g,7,13,13,13);break;
          case "file-open":path(g,5,2,13,2,17,6,17,18,5,18,5,2);path(g,13,2,13,6,17,6);path(g,3,11,9,11);path(g,6,8,9,11,6,14);break;
          case "save":path(g,3,3,15,3,17,5,17,17,3,17,3,3);path(g,6,3,6,8,13,8,13,3);path(g,6,17,6,12,14,12,14,17);break;
          case "save-as":path(g,3,3,15,3,17,5,17,17,3,17,3,3);path(g,6,3,6,8,13,8,13,3);path(g,6,17,6,12,14,12,14,17);path(g,12,13,17,8,19,10,14,15);break;
          case "copy":g.drawRoundRect(6,3,11,13,2,2);path(g,13,16,4,16,4,6);break;
          case "table":g.drawRoundRect(2,3,16,14,2,2);path(g,2,8,18,8);path(g,8,8,8,17);path(g,2,12,18,12);break;
          case "moon":
              Path2D moon=new Path2D.Double();moon.moveTo(13,2);moon.curveTo(2,2,1,14,8,17);
              moon.curveTo(13,20,17,16,18,13);moon.curveTo(9,15,7,7,13,2);moon.closePath();g.draw(moon);break;
          case "sun":
              g.drawOval(6,6,8,8);for(int ray=0;ray<8;ray++){path(g,10,1,10,3);g.rotate(Math.PI/4,10,10);}break;
          case "font-more":case "font-less":
              path(g,2,16,6,5,10,16);path(g,4,12,8,12);path(g,12,10,18,10);
              if(key.equals("font-more"))path(g,15,7,15,13);break;
          case "eye":
              g.draw(new QuadCurve2D.Double(1,10,10,-3,19,10));
              g.draw(new QuadCurve2D.Double(1,10,10,23,19,10));
              g.drawOval(7,7,6,6);break;
          case "eye-off":
              g.draw(new QuadCurve2D.Double(1,10,10,-3,19,10));
              g.draw(new QuadCurve2D.Double(1,10,10,23,19,10));
              g.drawOval(7,7,6,6);path(g,3,3,17,17);break;
          case "pointer":
              Path2D pointer=new Path2D.Double();pointer.moveTo(4,2);pointer.lineTo(16,11);pointer.lineTo(11,12);pointer.lineTo(14,18);pointer.lineTo(11,19);pointer.lineTo(8,13);pointer.lineTo(5,17);pointer.closePath();g.draw(pointer);break;
          case "bug":
              g.drawOval(7,5,7,10);g.drawArc(7,2,7,6,0,180);path(g,10,2,10,5);path(g,5,7,7,8);path(g,14,8,17,7);path(g,5,11,7,11);path(g,14,11,17,11);path(g,6,15,8,14);path(g,13,14,16,15);path(g,3,9,6,9);path(g,15,9,18,9);break;
          case "pixel":
              g.drawRect(2,3,15,13);path(g,5,7,6,7);path(g,9,7,10,7);path(g,13,7,14,7);path(g,5,11,6,11);path(g,9,11,10,11);path(g,13,11,14,11);break;
          case "head":path(g,10,3,10,17);path(g,3,10,17,10);break;
          case "lines":for(int yy:new int[]{4,10,16})path(g,2,yy,18,yy);break;
          case "undo":case "redo":
              if(key.equals("redo")){g.translate(20,0);g.scale(-1,1);}
              g.draw(new CubicCurve2D.Double(17,16,17,8,14,6,4,6));path(g,8,2,4,6,8,10);break;
          case "length":path(g,10,2,10,18);path(g,6,6,10,2,14,6);path(g,6,14,10,18,14,14);break;
          case "width":path(g,2,10,18,10);path(g,6,6,2,10,6,14);path(g,14,6,18,10,14,14);break;
          case "axis":path(g,3,15,16,4);g.drawOval(1,13,4,4);g.drawOval(14,2,4,4);break;
          case "ruler":path(g,2,12,13,2,18,7,7,17,2,12);path(g,10,5,12,7);path(g,7,8,9,10);break;
          case "roi":path(g,2,7,10,3,18,7,10,11,2,7);path(g,2,11,10,15,18,11);path(g,2,15,10,19,18,15);break;
          case "discard":path(g,4,5,16,5);path(g,7,5,7,3,13,3,13,5);path(g,5,5,6,17,14,17,15,5);path(g,8,8,8,14);path(g,12,8,12,14);break;
          case "pencil":
              g.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));path(g,3,5,8,5);path(g,3,8,6,8);path(g,7,16,16,7,18,9,9,18,6,19,7,16);path(g,14,8,16,10);break;
          case "edit":g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND,10,new float[]{3,3},0));g.drawRoundRect(2,4,16,12,4,4);break;
          case "accept":path(g,3,10,8,15,17,5);break;
          case "left":path(g,6,10,18,10);path(g,12,4,6,10,12,16);break;
          case "right":path(g,2,10,13,10);path(g,7,4,13,10,7,16);break;
          case "pan-left":path(g,13,4,7,10,13,16);break;
          case "pan-right":path(g,7,4,13,10,7,16);break;
          case "up":path(g,4,13,10,7,16,13);break;
          case "down":path(g,4,7,10,13,16,7);break;
          case "plus":case "minus":g.drawOval(2,2,11,11);path(g,12,12,17,17);path(g,5,7,10,7);if(key.equals("plus"))path(g,7,5,7,10);break;
          case "fit":path(g,3,8,3,3,8,3);path(g,12,3,17,3,17,8);path(g,17,12,17,17,12,17);path(g,8,17,3,17,3,12);break;
          case "expand":path(g,11,3,17,3,17,9);path(g,17,3,10,10);path(g,3,11,3,17,9,17);path(g,3,17,10,10);break;
          case "center":g.drawOval(4,4,12,12);path(g,10,1,10,6);path(g,10,14,10,19);path(g,1,10,6,10);path(g,14,10,19,10);break;
          case "review":g.drawRoundRect(2,2,12,15,2,2);path(g,5,6,11,6);path(g,5,10,8,10);path(g,9,14,12,17,18,10);break;
          case "guidance":path(g,2,3,18,3,18,14,9,14,5,18,5,14,2,14,2,3);path(g,5,7,14,7);path(g,5,10,11,10);break;
          case "info":g.drawOval(2,2,16,16);path(g,10,9,10,14);g.fillOval(9,5,2,2);break;
          case "gallery":for(int top:new int[]{3,11})for(int left:new int[]{3,11})g.drawRoundRect(left,top,6,6,2,2);break;
          case "panel":g.drawRoundRect(2,3,16,14,2,2);path(g,12,3,12,17);break;
        }
        g.dispose();
    }
    private static void path(Graphics2D g,int... pts){Path2D p=new Path2D.Double();p.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)p.lineTo(pts[i],pts[i+1]);g.draw(p);}
}
