package spermtracej.v088test;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.table.*;
import ij.ImagePlus;
import ij.gui.Roi;
import ij.gui.ShapeRoi;

/** Presentation of the current selection. No aggregate shape is constructed. */
final class ReportView {
    final ReportsWindow w;
    final ReportCollection data;
    final ReportStats results;
    final String[] params;
    ReportView(ReportsWindow window){
        w=window;data=w.data;results=w.analysis.result;
        params=new String[]{t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};
    }
    String t(String pt,String en){return w.t(pt,en);}
    String fmt(double d){return Double.isFinite(d)?String.format(UiText.english?Locale.US:new Locale("pt","BR"),"%.5g",d):"—";}
    String show(String s){return s.isEmpty()?t("Sem informação","Missing"):s;}
    String group(List<String> key){return AnalysisPlan.groupName(w.analysis.published.config.factors,key);}
    JLabel label(String text,boolean bold){JLabel label=w.theme.label(text,bold?14:12,bold);label.setToolTipText(text);return label;}
    JScrollPane grid(DefaultTableModel model){
        JTable table=w.table(model);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        for(int c=0;c<table.getColumnCount();c++){
            int width=table.getFontMetrics(table.getFont()).stringWidth(table.getColumnName(c))+30;
            for(int r=0;r<table.getRowCount();r++)width=Math.max(width,table.getFontMetrics(table.getFont()).stringWidth(String.valueOf(model.getValueAt(r,c)))+22);
            table.getColumnModel().getColumn(c).setPreferredWidth(Math.max(64,Math.min(350,width)));
        }
        return w.scrolling(table);
    }
    JPanel panel(){
        JPanel root=w.page();
        for(ReportCollection.Source source:w.analysis.published.projects)if(AnalysisPlan.sourceChanged(source)){
            w.analysis.invalidate();
            root.add(label(t("Projeto ausente ou alterado. Reabra a coleção para verificar a origem.","Missing or changed project. Reopen the collection to verify the source.")+" "+source,true),BorderLayout.NORTH);return root;
        }
        JPanel head=new JPanel(new GridLayout(0,1,0,3));head.setOpaque(false);
        AnalysisPlan plan=w.analysis.published;String groups=w.analysis.factors(plan.config.factors);
        head.add(label(t("Seleção","Selection")+" · "+groups+"   |   "+ReportAppearance.count(plan.projects.size(), "projeto", "projetos", "project", "projects")+"   ·   "+ReportAppearance.count(results.images, "imagem incluída", "imagens incluídas", "included image", "included images")+"   ·   "+ReportAppearance.count(results.cells, "célula aceita incluída", "células aceitas incluídas", "included accepted cell", "included accepted cells"),true));
        head.add(label(ReportAppearance.measureCounts(plan.total.cells,plan.completeCells),true));
        head.add(label(t("Imagens sem","Images missing")+"  µm/px "+results.uncalibrated+"   ·   "+w.fields()[3]+" "+results.missing[3]+"   ·   "+w.fields()[4]+" "+results.missing[4]+"   ·   "+w.fields()[1]+" "+results.missing[1]+"   ·   "+w.fields()[6]+" "+results.missing[6],false));
        if(!plan.baselineTreatments.isEmpty()){
            Set<String> linked=new TreeSet<>();int unresolved=0;
            for(Set<String> treatments:plan.baselineTreatments.values()){linked.addAll(treatments);if(treatments.isEmpty())unresolved++;}
            head.add(label(t("Basal · tratamentos com amostra correspondente: ","Baseline · treatments with matching samples: ")+String.join(", ",linked)+" · "+ReportAppearance.count(unresolved, "imagem sem vínculo identificado", "imagens sem vínculo identificado", "image without an identified link", "images without an identified link"),false));
        }
        head.add(label(AnalysisPlan.unitName(plan.config.unit)+" · "+AnalysisPlan.method(plan.config.unit),false));
        head.add(label(t("Filtros","Filters")+" · "+w.analysis.filters(plan.config)+" · "+ReportAppearance.count(plan.issues.size(), "pendência registrada", "pendências registradas", "review item", "review items"),false));
        JPanel heading=new JPanel(new BorderLayout());heading.setOpaque(false);heading.add(head);
        JButton export=w.theme.action("report-export",t("Exportar","Export"),"lucide/sheet",false,()->{});
        w.emphasize(export);
        JPopupMenu menu=new JPopupMenu();JMenuItem excel=new JMenuItem(t("Excel consolidado (.xlsx)","Consolidated Excel (.xlsx)"));
        excel.addActionListener(event->{if(w.analysis.published==plan)new CollectionExcel(UiText.english).dialog(w);});
        menu.add(excel);
        FigureExport figures=new FigureExport(this,plan);
        JMenu figure=new JMenu(t("Figura de Tendências 2D","2D trends figure"));
        for(String format:Arrays.asList("png","tiff","svg")){
            JMenuItem item=new JMenuItem(format.toUpperCase(Locale.ROOT));item.addActionListener(event->figures.dialog(format));figure.add(item);
        }
        menu.add(figure);
        JMenu reps=new JMenu(t("Figura de células representativas","Representative cell figure"));
        JMenu one=new JMenu(t("Célula selecionada","Selected cell"));
        JMenu all=new JMenu(t("Matriz completa","Full matrix"));
        for(JMenu scope:Arrays.asList(all,one)){
            for(String format:Arrays.asList("png","tiff","svg")){
                JMenuItem item=new JMenuItem(format.toUpperCase(Locale.ROOT));
                item.addActionListener(e->figures.representatives(format,scope==one));scope.add(item);
            }
            reps.add(scope);
        }
        menu.add(reps);
        export.addActionListener(event->{
            reps.setEnabled(figures.representativesReady());one.setEnabled(figures.gallery!=null&&figures.gallery.selectedKey!=null);
            figure.setEnabled(figures.ready()&&figures.current());
            figure.setToolTipText(t("Abra Tendências 2D e aguarde os contornos.","Open 2D trends and wait for the outlines."));
            Component button=(Component)event.getSource();menu.show(button,0,button.getHeight());
        });
        JPanel exportSlot=new JPanel(new GridBagLayout());
        exportSlot.setOpaque(false);
        exportSlot.add(export);
        heading.add(exportSlot,BorderLayout.EAST);
        root.add(heading,BorderLayout.NORTH);
        JPanel main=new JPanel(new BorderLayout());main.setOpaque(false);root.add(main);
        JPanel modes=w.bar();main.add(modes,BorderLayout.NORTH);ButtonGroup buttons=new ButtonGroup();
        JPanel body=new JPanel(new BorderLayout());body.setOpaque(false);main.add(body);
        JPanel[] pages=new JPanel[3];String[] titles={t("Estatísticas","Statistics"),t("Representativas","Representative cells"),t("Tendências 2D","2D trends")};
        for(int i=0;i<titles.length;i++){
            final int mode=i;JToggleButton button=new ReportSelectors.Mode(w,titles[i]);button.setName("report-mode-"+i);
            buttons.add(button);modes.add(button);
            button.addActionListener(event->{
                if(w.analysis.published!=plan)return;
                w.analysis.reportMode=mode;body.removeAll();
                if(pages[mode]==null){
                    if(mode==0)pages[mode]=statistics();
                    else if(mode==1){figures.gallery=new RepresentativeGallery(this);pages[mode]=figures.gallery.panel();}
                    else {figures.panel=new TrendsPanel(this);pages[mode]=figures.panel.panel();}
                }
                body.add(pages[mode]);body.revalidate();body.repaint();
            });
            if(i==w.analysis.reportMode)button.doClick(0);
        }
        return root;
    }
    JPanel statistics(){
        AnalysisPlan plan=w.analysis.published;
        JTabbedPane sections=new JTabbedPane();sections.setUI(new ReportSelectors.Sections(w.theme));sections.setOpaque(true);sections.setBackground(w.theme.token("panel"));sections.setFont(w.theme.font(13,true));
        DefaultTableModel stats=w.fixed(t("Grupo","Group"),t("Parâmetro","Parameter"),t("Células","Cells"),t("n válido","Valid n"),t("Média","Mean"),t("DP","SD"),t("Mín.","Min."),t("Máx.","Max."),t("Células sem escala","Uncalibrated cells"),t("Medidas inválidas","Invalid measures"));
        DefaultTableModel samples=w.fixed(t("Grupo","Group"),w.fields()[1],w.fields()[5],w.fields()[6],t("Parâmetro","Parameter"),"n",t("Média","Mean"),t("DP","SD"),t("Mín.","Min."),t("Máx.","Max."));
        for(Map.Entry<List<String>,ReportStats.Group> entry:results.groups.entrySet()){
            String name=group(entry.getKey());ReportStats.Group g=entry.getValue();
            for(int i=0;i<4;i++){ReportStats.Summary s=g.stats[i];stats.addRow(new Object[]{name,params[i],g.cells,s.n,s.n>0?fmt(s.mean):"—",fmt(s.sd()),fmt(s.min),fmt(s.max),s.uncalibrated,s.invalid});}
            for(Map.Entry<List<String>,ReportStats.Summary[]> unit:g.ejaculates.entrySet()){
                List<String> u=unit.getKey();String animal=show(u.get(0));
                if(!u.get(3).isEmpty())for(ReportCollection.Source source:data.sources)if(source.fingerprint.equals(u.get(3)))animal+=" ("+source+")";
                for(int i=0;i<4;i++){ReportStats.Summary s=unit.getValue()[i];samples.addRow(new Object[]{name,animal,show(u.get(1)),u.get(2),params[i],s.n,s.n>0?fmt(s.mean):"—",fmt(s.sd()),fmt(s.min),fmt(s.max)});}
            }
        }
        sections.addTab(t("Estatísticas descritivas","Descriptive statistics")+" · "+AnalysisPlan.unitName(plan.config.unit),grid(stats));
        sections.addTab(t("Por ejaculado","By ejaculate"),grid(samples));
        ReportSelectors.watchFocus(sections);
        for(int i=0;i<sections.getTabCount();i++){
            JLabel caption=w.theme.label(sections.getTitleAt(i),13,true);
            caption.setBorder(BorderFactory.createEmptyBorder(4,9,4,9));sections.setTabComponentAt(i,caption);
        }
        JPanel page=new JPanel(new BorderLayout());page.setBackground(w.theme.token("panel"));page.add(sections);return page;
    }
    void locate(ReportStats.Cell c)throws Exception{
        ReportCollection.Photo p=c.photo;
        try(java.util.zip.ZipFile z=new java.util.zip.ZipFile(p.source.file)){
            if(!ReportCollection.digest(z).equals(p.source.fingerprint))throw new java.io.IOException(t("Projeto modificado. Reabra a coleção.","Source changed. Reopen the collection."));
        }
        Sperm_Morphometry.Job job=new Sperm_Morphometry.Job(p.name);job.embeddedProject=p.source.file;job.embeddedEntry=ProjetoSapajus.imageKey(p.index);
        job.width=Integer.parseInt(p.source.original.getProperty("job."+p.index+".width"));job.height=Integer.parseInt(p.source.original.getProperty("job."+p.index+".height"));
        ImagePlus im=Sperm_Morphometry.loadJobImage(job);if(im==null)throw new java.io.IOException(p.name);
        Sperm_Morphometry.setScale(im,p.scale);im.setTitle(p.name+" · #"+c.id);im.setRoi((Roi)c.roi.clone());im.show();
    }
}
