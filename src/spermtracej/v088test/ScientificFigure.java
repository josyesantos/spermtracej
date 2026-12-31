package spermtracej.v088test;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.ImageOutputStream;
import ij.ImagePlus;
import ij.io.FileSaver;

/** Publication layout independent of window size, scroll position and UI theme. */
final class ScientificFigure {
    static final int plot=216;
    final ContourTrends trends;
    final AnalysisPlan plan;
    final boolean occupied,english;
    final List<String> header=new ArrayList<>(), rows=new ArrayList<>(), columns=new ArrayList<>();
    final Map<List<String>,String> labels=new LinkedHashMap<>();
    final int width,height,tileWidth,top;
    final boolean matrix;
    final Font font=new Font(Font.SANS_SERIF,Font.PLAIN,13);
    String t(String pt,String en){return english?en:pt;}

    ScientificFigure(ContourTrends trends,AnalysisPlan plan,boolean occupied,boolean english,String collection,String factors,String filters){
        this.trends=trends;this.plan=plan;this.occupied=occupied;this.english=english;
        if(trends.groups.values().stream().noneMatch(g->g.used>0))throw new IllegalArgumentException(t("Sem contornos utilizáveis.","No usable outlines."));
        header.add("SpermTraceJ "+SpermPanel.RELEASE+" · "+collection);
        header.add(t("Agrupamento · ","Grouping · ")+factors+"     "+t("Unidade · ","Unit · ")+AnalysisPlan.unitName(plan.config.unit));
        header.add(t("Filtros · ","Filters · ")+filters);
        header.add(t("Alinhamento rígido pelo eixo longitudinal · polaridade indeterminada (180°)","Rigid longitudinal alignment · undetermined polarity (180°)"));
        header.add(occupied?t("Branco 0% · preto 100% · ocupação média com peso igual por unidade · grade 144 × 144","White 0% · black 100% · mean occupancy with equal weight per unit · 144 × 144 grid"):
                            t("Cada traço representa um contorno real · escala física comum","Each line represents one observed outline · common physical scale"));
        BufferedImage sample=new BufferedImage(1,1,BufferedImage.TYPE_INT_RGB);
        Graphics2D metrics=sample.createGraphics();
        try{
            FontMetrics fm=metrics.getFontMetrics(font);
            int longest=plot;
            for(List<String> key:trends.groups.keySet()){
                String label=AnalysisPlan.groupName(plan.config.factors,key);
                labels.put(key,label);
                longest=Math.max(longest,fm.stringWidth(label));
                if(key.size()==2){
                    if(!rows.contains(key.get(0)))rows.add(key.get(0));
                    if(!columns.contains(key.get(1)))columns.add(key.get(1));
                }
            }
            matrix=!columns.isEmpty()&&columns.size()<=24&&(long)columns.size()*rows.size()<=Math.max(64L,4L*labels.size());
            if(matrix&&plan.config.factors.get(1)==4)columns.sort(Comparator.comparingInt(k->plan.phaseRanks.getOrDefault(k,Integer.MAX_VALUE)));
            tileWidth=longest+32;
            int cols=matrix?columns.size():Math.min(3,labels.size());
            int wide=cols*tileWidth+32;
            for(String line:header)wide=Math.max(wide,48+fm.stringWidth(line));
            width=wide;top=54+header.size()*21;
            height=top+(matrix?rows.size():(labels.size()+cols-1)/cols)*303+16;
        }finally{metrics.dispose();}
    }
    void write(Path path,String format)throws IOException{
        boolean vector=format.equals("svg");
        if(!vector&&!format.equals("png")&&!format.equals("tiff"))throw new IOException("Formato / Format");
        if(!vector && (4L*width*height>Math.min(24000000L,Runtime.getRuntime().maxMemory()/40)))
            throw new IOException(t("Figura muito grande para a memória disponível. Use SVG.","Figure exceeds the raster memory budget. Use SVG."));
        BufferedImage image=vector?null:new BufferedImage(width*2,height*2,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=vector?null:image.createGraphics();
        try(Writer xml=vector?Files.newBufferedWriter(path,StandardCharsets.UTF_8):null){
            if(vector)xml.write("<svg xmlns='http://www.w3.org/2000/svg' xmlns:xlink='http://www.w3.org/1999/xlink' width='"+width+"' height='"+height+"' viewBox='0 0 "+width+" "+height+"'><rect width='100%' height='100%' fill='white'/>\n");
            else{
                g.scale(2,2);g.setColor(Color.WHITE);g.fillRect(0,0,width,height);g.setColor(Color.BLACK);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            }
            label(g,xml,18,29,occupied?t("Ocupação espacial","Spatial occupancy"):t("Sobreposição de contornos","Outline overlay"),20);
            int y=52;
            for(String line:header){label(g,xml,18,y,line,13);y+=21;}
            int index=0;
            for(Map.Entry<List<String>,String> item:labels.entrySet()){
                List<String> key=item.getKey();ContourTrends.Group group=trends.groups.get(key);
                int x=18+tileWidth*(matrix?columns.indexOf(key.get(1)):index%3);
                y=top+303*(matrix?rows.indexOf(key.get(0)):index/3);index++;
                label(g,xml,x,y+19,item.getValue(),13);
                label(g,xml,x,y+40,group.used+"/"+group.observations.size()+(group.observations.size()==1?t(" contorno"," outline"):t(" contornos"," outlines"))+" · "+ReportAppearance.units(plan.config.unit,group.units.size(),english),13);
                if(group.used==0){label(g,xml,x,y+140,t("Sem contorno utilizável","No usable outline"),13);continue;}
                paintGroup(g,xml,group,x,y+49);
                double base=Math.pow(10,Math.floor(Math.log10(trends.span/3))),ratio=trends.span/(3*base);
                double bar=base*(ratio>=5?5:ratio>=2?2:1);
                Shape line=new Line2D.Double(x,y+278,x+plot*bar/trends.span,y+278);
                path(g,xml,line,1);label(g,xml,(int)Math.ceil(x+plot*bar/trends.span)+7,y+282,ReportAppearance.scale(bar,english),13);
            }
            if(vector)xml.write("<metadata>"+escape(record())+"</metadata></svg>"); 
        }finally{if(g!=null)g.dispose();}
        if(!vector)writeRaster(path,format,image,record());
    }
    static void writeRaster(Path path,String format,BufferedImage image,String record)throws IOException{
        if(format.equals("png"))writePng(path,image,record);
        if(format.equals("tiff")){
            ImagePlus imp=new ImagePlus("SpermTraceJ",image);
            imp.setProperty("Info",record);
            try{if(!new FileSaver(imp).saveAsTiff(path.toString()))throw new IOException("TIFF");}finally{imp.flush();}
        }
    }
    static String escape(String text){return text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");}
    static String field(Object value){return String.valueOf(value).replace("%","%25").replace("\t","%09").replace("\r","%0D").replace("\n","%0A");}
    String record(){
        StringBuilder info=new StringBuilder("SpermTraceJ ").append(SpermPanel.RELEASE).append('\n');
        for(String line:header)info.append(line).append('\n');
        info.append("mode=").append(occupied?"occupancy":"overlay").append("\nspan_um=").append(trends.span)
            .append("\ngrid=").append(ContourTrends.SIZE).append("\ngroup\tproject\tsignature\timage_index_0\tentry_index_0\tcell_id\tum_per_px\tstatus\n");
        for(Map.Entry<List<String>,ContourTrends.Group> item:trends.groups.entrySet()){
            for(ContourTrends.Observation o:item.getValue().observations){
                for(Object v:new Object[]{labels.get(item.getKey()),o.photo.source.file.getName(),o.photo.source.fingerprint,o.photo.index,o.entry,o.photo.accepted.get(o.entry),o.photo.scale})
                    info.append(field(v)).append('\t');
                info.append(field(o.issue==null?"used":o.issue)).append('\n');
            }
        }
        return info.toString();
    }
    private static void writePng(Path file,BufferedImage image,String record)throws IOException{
        ImageWriter writer=ImageIO.getImageWritersByFormatName("PNG").next();
        try(ImageOutputStream output=ImageIO.createImageOutputStream(file.toFile())){
            writer.setOutput(output);ImageWriteParam param=writer.getDefaultWriteParam();
            IIOMetadata meta=writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image),param);
            String name="javax_imageio_png_1.0";
            IIOMetadataNode root=new IIOMetadataNode(name), text=new IIOMetadataNode("iTXt"), entry=new IIOMetadataNode("iTXtEntry");
            entry.setAttribute("keyword","SpermTraceJ");entry.setAttribute("compressionFlag","FALSE");entry.setAttribute("compressionMethod","0");
            entry.setAttribute("languageTag","");entry.setAttribute("translatedKeyword","");entry.setAttribute("text",record);
            root.appendChild(text);text.appendChild(entry);meta.mergeTree(name,root);
            writer.write(null,new IIOImage(image,null,meta),param);
        }finally{writer.dispose();}
    }
    void paintGroup(Graphics2D g,Writer xml,ContourTrends.Group group,int x,int y)throws IOException{
        if(occupied){
            if(g!=null)g.drawImage(group.occupancy,x,y,plot,plot,null);
            else{
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(group.occupancy,"png",bytes);
                xml.write("<image x='"+x+"' y='"+y+"' width='"+plot+"' height='"+plot+"' style='image-rendering:pixelated' xlink:href='data:image/png;base64,"+Base64.getEncoder().encodeToString(bytes.toByteArray())+"'/>\n");
            }
            return;
        }
        AffineTransform at=AffineTransform.getTranslateInstance(x+plot/2.,y+plot/2.);
        at.scale(plot/trends.span,plot/trends.span);
        double opacity=Math.max(32,Math.min(210,220/(int)Math.sqrt(group.used)))/255.;
        for(ContourTrends.Observation o:group.observations)if(o.outline!=null)path(g,xml,at.createTransformedShape(o.outline),opacity);
    }
    private void label(Graphics2D g,Writer xml,int x,int y,String value,int size)throws IOException{
        if(g!=null){g.setFont(font.deriveFont((float)size));g.drawString(value,x,y);}
        else xml.write("<text x='"+x+"' y='"+y+"' font-family='sans-serif' font-size='"+size+"'>"+value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")+"</text>\n");
    }
    private void path(Graphics2D g,Writer xml,Shape shape,double opacity)throws IOException{
        if(g!=null){
            g.setComposite(AlphaComposite.SrcOver.derive((float)opacity));g.draw(shape);g.setComposite(AlphaComposite.SrcOver);return;
        }
        xml.write("<path d='"+pathData(shape)+"' stroke='black' stroke-opacity='"+opacity+"' fill='none'/>\n");
    }
    static String pathData(Shape shape){
        StringBuilder commands=new StringBuilder();double[] c=new double[6];
        for(PathIterator it=shape.getPathIterator(null);!it.isDone();it.next()){
            int type=it.currentSegment(c);commands.append("MLQCZ".charAt(type));
            int count=type==PathIterator.SEG_CLOSE?0:type==PathIterator.SEG_CUBICTO?6:type==PathIterator.SEG_QUADTO?4:2;
            for(int i=0;i<count;i++)commands.append(c[i]).append(' ');
        }
        return commands.toString();
    }
}
