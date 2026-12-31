package spermtracej.v088test;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import static spermtracej.v088test.ReportStats.*;

/** Uses the published gallery selection and its common calibrated field of view. */
final class RepresentativeFigure {
    static final int PHOTO=448, ROW=556;
    final boolean english=UiText.english,aligned;
    final double span;
    final int columns;
    final List<String> titles=new ArrayList<>(),header=new ArrayList<>();
    final List<Cell> cells=new ArrayList<>();
    final List<Integer> candidates=new ArrayList<>();
    String t(String pt,String en){return english?en:pt;}
    RepresentativeFigure(RepresentativeGallery gallery,boolean single){
        aligned=gallery.aligned;span=gallery.span;
        List<List<String>> keys=new ArrayList<>();
        if(single){if(gallery.selectedKey==null)throw new IllegalArgumentException("Seleção / Selection");
            keys.add(gallery.selectedKey);columns=1;}
        else if(gallery.matrix){columns=gallery.cols.size();for(String row:gallery.rows)for(String col:gallery.cols)keys.add(Arrays.asList(row,col));}
        else{keys.addAll(gallery.keys);columns=Math.max(1,Math.min(3,keys.size()));}
        for(List<String> key:keys){
            Group group=gallery.view.results.groups.get(key);
            cells.add(group==null?null:group.representative);candidates.add(group==null?0:group.candidates.size());
            titles.add(gallery.view.group(key));
        }
        header.add(t("Células representativas observadas","Observed representative cells"));
        header.add(aligned?t("Orientação alinhada · polaridade indeterminada (180°)","Aligned orientation · undetermined polarity (180°)"):
                           t("Orientação original","Original orientation"));
        header.add("SpermTraceJ "+SpermPanel.RELEASE+" · "+gallery.w.analysis.factors(gallery.plan.config.factors)+" · "+gallery.w.analysis.filters(gallery.plan.config));
    }
    void write(Path file,String format)throws IOException{
        boolean svg=format.equals("svg");
        if(!svg&&!format.equals("png")&&!format.equals("tiff"))throw new IOException("Formato / Format");
        int tile=PHOTO+36,width;
        Graphics2D metric=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB).createGraphics();
        try{
            metric.setFont(new Font("SansSerif",Font.PLAIN,18));
            for(String title:titles)tile=Math.max(tile,metric.getFontMetrics().stringWidth(title)+32);
            width=Math.addExact(32,Math.multiplyExact(tile,columns));
            for(String line:header)width=Math.max(width,metric.getFontMetrics().stringWidth(line)+48);
        }finally{metric.dispose();}
        int height=Math.addExact(120,Math.multiplyExact(ROW,(cells.size()+columns-1)/columns));
        if(!svg&&(long)width*height>Math.min(24000000L,Runtime.getRuntime().maxMemory()/40))
            throw new IOException(t("Matriz extensa. Use SVG ou exporte uma célula.","Large matrix. Use SVG or export a single cell."));
        BufferedImage raster=svg?null:new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=svg?null:raster.createGraphics();
        StringBuilder info=new StringBuilder(String.join("\n",header)).append("\nspan_um=").append(span)
            .append("\ncriterion=Minimum Euclidean distance to cell mean after sample-SD standardization of four valid measures; constant parameters omitted; ties by project signature, image index, cell ID and entry index.")
            .append("\ngroup\tproject\tsignature\timage_name\timage_index_0\tentry_index_0\tcell_id\tum_per_px\tcandidates\n");
        try(Writer xml=svg?Files.newBufferedWriter(file,StandardCharsets.UTF_8):null){
            if(svg)xml.write("<svg xmlns='http://www.w3.org/2000/svg' xmlns:xlink='http://www.w3.org/1999/xlink' width='"+width+"' height='"+height+"'><rect width='100%' height='100%' fill='white'/>");
            else{g.setColor(Color.WHITE);g.fillRect(0,0,width,height);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);}
            for(int i=0;i<header.size();i++)label(g,xml,16,29+i*29,header.get(i),i==0?24:18);
            int count=0;
            for(int i=0;i<cells.size();i++){
                int x=16+(i%columns)*tile,y=110+(i/columns)*ROW;
                String title=titles.get(i);label(g,xml,x,y+20,title,18);
                Cell c=cells.get(i);info.append(ScientificFigure.field(title)).append('\t');
                if(c==null){
                    label(g,xml,x,y+65,t("Sem célula representativa elegível","No eligible representative cell"),18);
                    info.append("no eligible representative\n");continue;
                }
                count++;label(g,xml,x,y+47,"#"+c.id+" · n = "+candidates.get(i),17);
                for(Object v:new Object[]{c.photo.source.file.getName(),c.photo.source.fingerprint,c.photo.name,c.photo.index,c.entry,c.id,c.photo.scale})
                    info.append(ScientificFigure.field(v)).append('\t');
                info.append(candidates.get(i)).append('\n');
                BufferedImage original=CollectionWorkspace.read(c.photo);
                if(original==null)throw new IOException(t("Fotografia indisponível · ","Unavailable photograph · ")+c.photo.name);
                AffineTransform at=AffineTransform.getScaleInstance(PHOTO/112.,PHOTO/112.);
                at.concatenate(RepresentativeGallery.display(c,span,aligned?RepresentativeGallery.longitudinalAngle(c):0));
                BufferedImage crop=new BufferedImage(PHOTO,PHOTO,BufferedImage.TYPE_INT_RGB);
                Graphics2D photo=crop.createGraphics();
                try{photo.setColor(Color.DARK_GRAY);photo.fillRect(0,0,PHOTO,PHOTO);photo.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);photo.drawImage(original,at,null);}finally{photo.dispose();}
                int top=y+58;
                Shape outline=AffineTransform.getTranslateInstance(x,top).createTransformedShape(at.createTransformedShape(CollectionWorkspace.shapeOf(c.roi)));
                double base=Math.pow(10,Math.floor(Math.log10(span/3))),ratio=span/(3*base),bar=base*(ratio>=5?5:ratio>=2?2:1);
                double end=x+PHOTO*bar/span;
                if(svg){
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(crop,"png",bytes);
                    xml.write("<image x='"+x+"' y='"+top+"' width='"+PHOTO+"' height='"+PHOTO+"' xlink:href='data:image/png;base64,"+Base64.getEncoder().encodeToString(bytes.toByteArray())+"'/>");
                    xml.write("<path fill='none' stroke='#32ff6e' stroke-width='2' d='"+ScientificFigure.pathData(outline)+"'/><line x1='"+x+"' x2='"+end+"' y1='"+(top+PHOTO+20)+"' y2='"+(top+PHOTO+20)+"' stroke='black' stroke-width='2'/>");
                }else{
                    g.drawImage(crop,x,top,null);g.setStroke(new BasicStroke(2));g.setColor(new Color(50,255,110));g.draw(outline);
                    g.setColor(Color.BLACK);g.draw(new Line2D.Double(x,top+PHOTO+20,end,top+PHOTO+20));
                }
                label(g,xml,(int)Math.ceil(end)+9,top+PHOTO+26,ReportAppearance.scale(bar,english),17);
            }
            if(count==0)throw new IOException(t("Sem representativas elegíveis.","No eligible representatives."));
            if(svg)xml.write("<metadata>"+ScientificFigure.escape(info.toString())+"</metadata></svg>");
        }finally{if(g!=null)g.dispose();}
        if(!svg)ScientificFigure.writeRaster(file,format,raster,info.toString());
    }
    private void label(Graphics2D g,Writer xml,int x,int y,String s,int size)throws IOException{
        if(g!=null){g.setColor(Color.BLACK);g.setFont(new Font("SansSerif",Font.PLAIN,size));g.drawString(s,x,y);}
        else xml.write("<text x='"+x+"' y='"+y+"' font-family='sans-serif' font-size='"+size+"'>"+ScientificFigure.escape(s)+"</text>");
    }
}
