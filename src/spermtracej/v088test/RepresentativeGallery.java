package spermtracej.v088test;

import ij.ImagePlus;
import ij.gui.ShapeRoi;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import static spermtracej.v088test.ReportStats.*;

final class RepresentativeGallery {
    final ReportView view;
    final ReportsWindow w;
    final AnalysisPlan plan;
    final List<List<String>> keys;
    final List<String> rows=new ArrayList<>(),cols=new ArrayList<>();
    final Map<Cell,ImageIcon> thumbnails=new LinkedHashMap<Cell,ImageIcon>(32,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Cell,ImageIcon> e){return size()>128;}
    };
    final Set<Cell> loading=new HashSet<>(),unavailable=new HashSet<>();
    boolean matrix,aligned;
    List<String> selectedKey;
    int orientationRevision;
    double span=1;
    RepresentativeGallery(ReportView v){
        view=v;w=v.w;plan=w.analysis.published;keys=new ArrayList<>(v.results.groups.keySet());
        for(List<String> key:keys){
            Cell cell=v.results.groups.get(key).representative;
            if(cell!=null){Rectangle b=cell.roi.getBounds();span=Math.max(span,1.55*Math.hypot(b.width,b.height)*cell.photo.scale);}
        }
        if(plan.config.factors.size()==2){
            Set<String> r=new LinkedHashSet<>(),c=new LinkedHashSet<>();for(List<String> k:keys){r.add(k.get(0));c.add(k.get(1));}
            rows.addAll(r);cols.addAll(c);matrix=(long)r.size()*c.size()<=Math.max(64L,4L*keys.size())&&cols.size()<=24;
            if(plan.config.factors.get(1)==4)cols.sort(Comparator.comparingInt(s->plan.phaseRanks.getOrDefault(s,Integer.MAX_VALUE)));
        }
    }
    static double longitudinalAngle(Cell cell){
        String prefix="job."+cell.photo.index+".entry."+cell.entry+".";
        Properties properties=cell.photo.source.original;
        double[] axis=Boolean.parseBoolean(properties.getProperty(prefix+"axis"))
                ?ReportStats.line(properties,prefix+"axis."):new HeadChords(cell.roi).measure(null,null);
        return angle(axis);
    }
    static double angle(double[] axis){
        double dx=axis[2]-axis[0],dy=axis[3]-axis[1];
        if(!Double.isFinite(dx)||!Double.isFinite(dy)||Math.hypot(dx,dy)<1e-8)
            throw new IllegalArgumentException("Invalid longitudinal axis");
        // An undirected line: reversing endpoints gives exactly the same pose.
        if(dx<0||(dx==0&&dy<0)){dx=-dx;dy=-dy;}
        return Math.atan2(dy,dx);
    }
    static AffineTransform pose(Rectangle bounds,double radians){
        AffineTransform rigid=AffineTransform.getRotateInstance(-radians);
        rigid.translate(-bounds.getCenterX(),-bounds.getCenterY());
        return rigid;
    }
    static AffineTransform display(Cell cell,double span,double radians){
        AffineTransform view=AffineTransform.getTranslateInstance(56,56);
        double zoom=112*cell.photo.scale/span;
        view.scale(zoom,zoom);
        view.concatenate(pose(cell.roi.getBounds(),radians));
        return view;
    }
    static BufferedImage crop(Cell cell,double span){return crop(cell,span,false);}
    static BufferedImage crop(Cell cell,double span,boolean aligned){
        if(AnalysisPlan.sourceChanged(cell.photo.source))return null;
        BufferedImage original=CollectionWorkspace.read(cell.photo);
        if(original==null)return null;
        return render(cell,span,aligned,original);
    }
    static BufferedImage render(Cell cell,double span,boolean aligned,BufferedImage original){
        int size=112;
        AffineTransform at=display(cell,span,aligned?longitudinalAngle(cell):0);
        BufferedImage thumb=new BufferedImage(size,size,BufferedImage.TYPE_INT_RGB);Graphics2D g=thumb.createGraphics();
        try{
            g.setColor(Color.DARK_GRAY);g.fillRect(0,0,size,size);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(original,at,null);g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            Shape shape=CollectionWorkspace.shapeOf(cell.roi);g.setColor(new Color(50,255,110));g.draw(at.createTransformedShape(shape));
            double base=Math.pow(10,Math.floor(Math.log10(span/3))),ratio=span/(3*base);
            double bar=base*(ratio>=5?5:ratio>=2?2:1);int width=(int)Math.round(size*bar/span);
            g.setColor(new Color(0,0,0,185));g.fillRect(0,size-19,size,19);g.setColor(Color.WHITE);g.drawLine(5,size-8,5+width,size-8);
            g.drawString(ReportAppearance.scale(bar,UiText.english),9+width,size-5);
        }finally{g.dispose();}
        return thumb;
    }
    List<String> key(int r,int c){return matrix?Arrays.asList(rows.get(r),cols.get(c-1)):keys.get(r);}
    JPanel panel(){
        JPanel page=w.page(),detail=w.theme.stack();JPanel bar=w.bar();
        bar.add(w.button(view.t("Critério","Method"),()->JOptionPane.showMessageDialog(w.root,view.t(
            "Uma célula real por grupo, entre as que possuem contorno e quatro medidas válidas. Menor distância euclidiana à média celular após padronização por DP amostral. Parâmetros constantes são omitidos. Empates seguem assinatura do projeto, índice da imagem, ID e índice da entrada.",
            "One observed cell per group among cells with a contour and four valid measures. Minimum Euclidean distance from the cell mean after scaling by sample SD. Constant parameters are omitted. Ties use project signature, image index, cell ID and entry index."))));
        JComboBox<String> orientation=new JComboBox<>(new String[]{view.t("Orientação original","Original orientation"),view.t("Orientação alinhada","Aligned orientation")});
        orientation.setName("representative-orientation");bar.add(orientation);
        JLabel hint=view.label(view.t("Escala física comum","Common physical scale"),false);
        JPanel header=new JPanel(new GridLayout(0,1));header.setOpaque(false);header.add(bar);header.add(hint);page.add(header,BorderLayout.NORTH);
        AbstractTableModel model=new AbstractTableModel(){
            public int getRowCount(){return matrix?rows.size():keys.size();}
            public int getColumnCount(){return matrix?1+cols.size():2;}
            public String getColumnName(int c){
                if(c==0)return matrix?w.fields()[plan.config.factors.get(0)]:view.t("Grupo","Group");
                return matrix?AnalysisPlan.label(plan.config.factors.get(1),cols.get(c-1)):view.t("Célula","Cell");
            }
            public Object getValueAt(int r,int c){
                if(c==0)return matrix?AnalysisPlan.label(plan.config.factors.get(0),rows.get(r)):view.group(keys.get(r));
                Group g=view.results.groups.get(key(r,c));return g==null?null:g.representative;
            }
        };
        JTable table=ReportAppearance.table(model);table.setBackground(w.theme.token("panel"));table.setForeground(w.theme.color(2));table.setFont(w.theme.font(13,false));table.setCellSelectionEnabled(true);table.setRowHeight(138);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);table.getColumnModel().getColumn(0).setPreferredWidth(170);
        DefaultTableCellRenderer renderer=new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable tbl,Object value,boolean sel,boolean focus,int row,int col){
                super.getTableCellRendererComponent(tbl,"—",sel,focus,row,col);setIcon(null);setToolTipText(ReportAppearance.fullTip(view.group(key(tbl.convertRowIndexToModel(row),tbl.convertColumnIndexToModel(col)))));setHorizontalAlignment(CENTER);setHorizontalTextPosition(CENTER);setVerticalTextPosition(BOTTOM);
                if(value instanceof Cell){
                    Cell cell=(Cell)value;ImageIcon icon=thumbnails.get(cell);setIcon(icon);setText("#"+cell.id+(unavailable.contains(cell)?view.t(" · sem recorte"," · unavailable"):""));
                    if(icon==null&&!unavailable.contains(cell)&&loading.add(cell)){
                        final int revision=orientationRevision;final boolean useAxis=aligned;
                        new SwingWorker<BufferedImage,Void>(){
                            protected BufferedImage doInBackground(){return crop(cell,span,useAxis);}
                            protected void done(){if(revision!=orientationRevision)return;loading.remove(cell);try{BufferedImage image=get();if(image==null)unavailable.add(cell);else thumbnails.put(cell,new ImageIcon(image));}catch(Exception e){unavailable.add(cell);}tbl.repaint();}
                        }.execute();
                    }
                }return this;
            }
        };
        for(int j=1;j<table.getColumnCount();j++){table.getColumnModel().getColumn(j).setPreferredWidth(145);table.getColumnModel().getColumn(j).setCellRenderer(renderer);}
        orientation.addActionListener(event->{
            aligned=orientation.getSelectedIndex()==1;
            orientationRevision++;thumbnails.clear();loading.clear();unavailable.clear();
            hint.setText(aligned?view.t("Eixo longitudinal horizontal · ambiguidade de 180° · polaridade anatômica indeterminada","Horizontal longitudinal axis · 180° ambiguity · anatomical polarity undetermined"):view.t("Escala física comum","Common physical scale"));
            table.repaint();
        });
        Runnable update=()->{
            int r=table.getSelectedRow(),c=table.getSelectedColumn();detail.removeAll();selectedKey=null;
            if(r>=0&&c>=1){
                List<String> k=key(r,c);Group g=view.results.groups.get(k);
                if(g!=null&&g.representative!=null){
                    selectedKey=k;Cell cell=g.representative;ReportCollection.Photo p=cell.photo;
                    w.theme.append(detail,view.label(view.group(k)+" · #"+cell.id+" · "+g.candidates.size()+(g.candidates.size()==1?view.t(" candidata"," candidate"):view.t(" candidatas"," candidates")),true),1);
                    JLabel origin=view.label(p.source+" / "+p.directory+" / "+p.name,false);origin.setToolTipText(p.source.file+" / "+p.path);w.theme.append(detail,origin,1);
                    List<String> values=new ArrayList<>();for(int i=0;i<4;i++)values.add(view.params[i]+" "+view.fmt(cell.values[i]));
                    w.theme.append(detail,view.label(String.join(" · ",values),false),1);
                    w.theme.append(detail,view.label(view.fmt(p.scale)+" µm/px · "+p.origin.label(UiText.english)+" · z "+view.fmt(g.distance),false),1);
                    JPanel actions=w.bar();actions.add(w.button(view.t("Abrir imagem original","Open source image"),()->view.locate(cell)));
                    actions.add(w.button(view.t("Localizar na Coleção","Locate in Collection"),()->w.analysis.locate(new AnalysisPlan.Issue(p,cell.entry,"",false))));w.theme.append(detail,actions,1);
                }else w.theme.append(detail,view.label(view.t("Sem célula representativa nesta combinação.","No representative cell for this combination."),false),1);
            }detail.revalidate();detail.repaint();
        };
        table.getSelectionModel().addListSelectionListener(e->update.run());table.getColumnModel().getSelectionModel().addListSelectionListener(e->update.run());
        javax.swing.table.JTableHeader headings=table.getTableHeader();
        Color headerFill=w.theme.color(1);
        headings.setBackground(headerFill);
        headings.setForeground(ReportSelectors.ink(w.theme,headerFill,true));
        DefaultTableCellRenderer caption=new DefaultTableCellRenderer();
        caption.setHorizontalAlignment(SwingConstants.CENTER);
        caption.setBackground(headerFill);caption.setForeground(headings.getForeground());
        caption.setFont(w.theme.font(13,true));
        caption.setBorder(BorderFactory.createMatteBorder(0,0,1,1,w.theme.token("border")));
        headings.setDefaultRenderer(caption);
        JScrollPane matrixScroll=new JScrollPane(table);
        matrixScroll.setColumnHeaderView(headings);matrixScroll.getColumnHeader().setBackground(headerFill);
        page.add(matrixScroll);page.add(detail,BorderLayout.SOUTH);
        if(!keys.isEmpty()){List<String> first=keys.get(0);table.changeSelection(0,matrix?cols.indexOf(first.get(1))+1:1,false,false);}
        table.getTableHeader().setReorderingAllowed(false);return page;
    }
}
