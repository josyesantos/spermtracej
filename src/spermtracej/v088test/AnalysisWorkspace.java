package spermtracej.v088test;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import static spermtracej.v088test.AnalysisPlan.*;

final class AnalysisWorkspace {
    final ReportsWindow w;
    AnalysisPlan preview, published;
    ReportStats result;
    AnalysisWorkspace(ReportsWindow w){this.w=w;}
    String t(String pt,String en){return w.t(pt,en);}
    Settings settings(){return w.data.analysis;}
    int reportMode;
    boolean stale;
    void invalidate(){stale|=published!=null;published=null;result=null;preview=null;reportMode=0;}
    String factors(List<Integer> factors){
        List<String> names=new ArrayList<>();for(int i:factors)names.add(w.fields()[i]);
        return names.isEmpty()?t("Nenhum · conjunto completo","None · complete set"):String.join(" × ",names);
    }
    String filters(Settings settings){
        List<String> parts=new ArrayList<>();
        for(Map.Entry<Integer,Set<String>> e:settings.filters.entrySet()){
            List<String> values=new ArrayList<>();for(String value:e.getValue())values.add(label(e.getKey(),value));
            parts.add(w.fields()[e.getKey()]+" = "+(values.isEmpty()?t("Nenhum valor","No values"):String.join(", ",values)));
        }
        return parts.isEmpty()?t("Todos os registros incluídos","All included records"):String.join(" · ",parts);
    }
    void update(boolean savedSetting){
        invalidate();if(savedSetting)w.dirty=true;w.refresh();
    }
    void chooseFactors(){
        DefaultListModel<Integer> model=new DefaultListModel<>();for(int i:settings().factors)model.addElement(i);
        JList<Integer> list=new JList<>(model);list.setCellRenderer((l,v,i,sel,focus)->new DefaultListCellRenderer()
            .getListCellRendererComponent(l,w.fields()[v],i,sel,focus));
        JComboBox<String> available=new JComboBox<>(w.fields());
        JPanel buttons=w.bar();buttons.add(available);buttons.add(w.theme.icon("analysis-factor-add","Adicionar campo","Add field","lucide/list-start",()->{
            int i=available.getSelectedIndex();if(!model.contains(i)){model.addElement(i);list.setSelectedIndex(model.size()-1);}
        }));
        buttons.add(w.theme.icon("analysis-factor-remove","Remover campo","Remove field","lucide/list-x",()->{int i=list.getSelectedIndex();if(i>=0)model.remove(i);}));
        for(int step:new int[]{-1,1})buttons.add(w.theme.icon(step<0?"analysis-factor-up":"analysis-factor-down",step<0?"Mover para cima":"Mover para baixo",step<0?"Move up":"Move down",step<0?"lucide/chevron-up":"lucide/chevron-down",()->{
            int i=list.getSelectedIndex(),j=i+step;if(i>=0&&j>=0&&j<model.size()){int value=model.remove(i);model.insertElementAt(value,j);list.setSelectedIndex(j);}
        }));
        JPanel panel=new JPanel(new BorderLayout());panel.add(buttons,BorderLayout.NORTH);panel.add(new JScrollPane(list));
        if(JOptionPane.showConfirmDialog(w.root,panel,t("Campos e ordem do agrupamento","Grouping fields and order"),JOptionPane.OK_CANCEL_OPTION)!=0)return;
        List<Integer> chosen=Collections.list(model.elements());if(!chosen.equals(settings().factors)){settings().factors.clear();settings().factors.addAll(chosen);update(true);}
    }
    void chooseFilters(){
        JTabbedPane tabs=new JTabbedPane();
        List<JList<String>> lists=new ArrayList<>();List<JCheckBox> restrict=new ArrayList<>();
        for(int i=0;i<w.fields().length;i++){
            final int field=i;Set<String> levels=new LinkedHashSet<>();for(ReportCollection.Photo p:w.data.photos())if(p.eligible())levels.add(raw(p,i));
            Set<String> selected=settings().filters.get(i);if(selected!=null)levels.addAll(selected);
            DefaultListModel<String> model=new DefaultListModel<>();for(String s:levels)model.addElement(s);
            JList<String> list=new JList<>(model);lists.add(list);list.setCellRenderer((l,v,idx,sel,focus)->new DefaultListCellRenderer().getListCellRendererComponent(l,label(field,v),idx,sel,focus));
            JCheckBox use=new JCheckBox(t("Restringir aos valores selecionados","Restrict to selected values"),selected!=null);restrict.add(use);
            if(selected!=null){for(int j=0;j<model.size();j++)if(selected.contains(model.get(j)))list.addSelectionInterval(j,j);}
            list.setEnabled(use.isSelected());use.addActionListener(e->list.setEnabled(use.isSelected()));
            JPanel panel=new JPanel(new BorderLayout());panel.add(use,BorderLayout.NORTH);panel.add(new JScrollPane(list));tabs.addTab(w.fields()[i],panel);
        }
        tabs.setPreferredSize(new Dimension(530,280));
        if(JOptionPane.showConfirmDialog(w.root,tabs,t("Filtros temporários","Temporary filters"),JOptionPane.OK_CANCEL_OPTION)!=0)return;
        Map<Integer,Set<String>> chosen=new LinkedHashMap<>();for(int i=0;i<lists.size();i++)if(restrict.get(i).isSelected())chosen.put(i,new LinkedHashSet<>(lists.get(i).getSelectedValuesList()));
        if(!chosen.equals(settings().filters)){settings().filters.clear();settings().filters.putAll(chosen);update(false);}
    }
    JPanel section(String title,Component child){return w.workspace.section(title,child);}
    JButton chooser(String text,ReportsWindow.Task task){
        JButton button=w.theme.action("analysis-chooser",text,"lucide/chevron-down",false,task::run);button.setToolTipText(text);return button;
    }
    JPanel panel(){
        preview=new AnalysisPlan(w.data,settings(),w.fields());
        AnalysisPlan plan=preview;
        JPanel root=w.page(),config=w.theme.stack();
        w.theme.append(config,w.theme.label(t("Agrupar por","Group by"),13,true),1);
        w.theme.append(config,chooser(factors(settings().factors),this::chooseFactors),3);
        w.theme.append(config,w.theme.label(t("Unidade descritiva","Descriptive unit"),13,true),1);
        JComboBox<String> unit=new JComboBox<>();for(Unit u:Unit.values())unit.addItem(unitName(u));
        unit.setToolTipText(method(settings().unit));unit.setSelectedIndex(settings().unit.ordinal());unit.addActionListener(e->{settings().unit=Unit.values()[unit.getSelectedIndex()];update(true);});
        w.theme.append(config,unit,2);
        w.theme.append(config,w.theme.label(t("Filtros temporários","Temporary filters"),13,true),1);
        w.theme.append(config,chooser(filters(settings()),this::chooseFilters),2);
        JPanel audit=new JPanel(new BorderLayout());audit.setOpaque(false);
        String counts=ReportAppearance.count(plan.projects.size(), "projeto","projetos","project","projects")+" · "+ReportAppearance.units(AnalysisPlan.Unit.IMAGE,plan.total.images,UiText.english)+" · "+ReportAppearance.count(plan.total.cells,"célula aceita/incluída","células aceitas/incluídas","accepted/included cell","accepted/included cells");
        JPanel totals=w.theme.stack();totals.add(w.theme.label(counts,13,true));
        totals.add(w.theme.label(ReportAppearance.measureCounts(plan.total.cells,plan.completeCells),13,false));audit.add(totals,BorderLayout.NORTH);
        DefaultTableModel problems=w.fixed(t("Estado","Status"),t("Projeto / imagem","Project / image"),t("Pendência","Issue"));
        for(Issue i:plan.issues)problems.addRow(new Object[]{i.blocking?t("Impede geração","Blocking"):t("Aviso","Warning"),i.photo.source+" / "+i.photo.name+(i.entry==null?"":" #"+i.photo.accepted.get(i.entry)),i.detail});
        JTable issues=w.table(problems);issues.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);issues.getColumnModel().getColumn(2).setPreferredWidth(320);
        if(plan.issues.isEmpty()){
            JPanel clear=w.theme.stack();
            w.theme.append(clear,w.theme.label(plan.ready()?t("Dados consistentes","Data consistent"):t("Sem observações válidas","No valid observations"),15,true),5);
            w.theme.append(clear,w.theme.label(t("Imagens sem calibração: ","Images without calibration: ")+plan.missingScale,13,false),2);
            w.theme.append(clear,w.theme.label(t("Células com medidas inválidas: ","Cells with invalid measurements: ")+plan.invalidEntries,13,false),2);
            audit.add(clear);
        }else{
            issues.addMouseMotionListener(new java.awt.event.MouseMotionAdapter(){
                public void mouseMoved(java.awt.event.MouseEvent e){
                    int row=issues.rowAtPoint(e.getPoint());if(row>=0){Issue i=plan.issues.get(issues.convertRowIndexToModel(row));issues.setToolTipText(i.photo.source+" / "+i.photo.name+" · "+i.detail);}
                }
            });
            audit.add(w.scrolling(issues));
        }
        JPanel actions=w.bar();
        JButton locate=w.button(t("Localizar na Coleção","Locate in Collection"),()->{
            int row=issues.getSelectedRow();if(row>=0)locate(plan.issues.get(issues.convertRowIndexToModel(row)));
        });locate.setEnabled(false);issues.getSelectionModel().addListSelectionListener(e->locate.setEnabled(issues.getSelectedRow()>=0));if(!plan.issues.isEmpty())actions.add(locate);
        if(!plan.repeatKeys.isEmpty()){
            JButton repeat=w.button(t("Repetição intencional","Intentional repeat"),()->{
                int row=issues.getSelectedRow();if(row<0)return;
                String key=plan.repeatKeys.get(plan.issues.get(issues.convertRowIndexToModel(row)));if(key==null)return;
                boolean registered=w.data.intentional.contains(key);
                String prompt=registered?t("Remover o registro de repetição intencional?","Remove intentional repeat designation?"):
                    t("Registrar estas duas mensurações como repetição intencional? Elas permanecem no relatório e podem representar a mesma unidade biológica.","Record these two measurements as intentional repeats? Both remain in the report and may represent the same biological unit.");
                if(JOptionPane.showConfirmDialog(w.root,prompt,t("Conferência","Review"),JOptionPane.YES_NO_OPTION)!=0)return;
                if(registered)w.data.intentional.remove(key);else w.data.intentional.add(key);
                w.changed();
            });repeat.setEnabled(false);actions.add(repeat);
            issues.getSelectionModel().addListSelectionListener(e->{int i=issues.getSelectedRow();repeat.setEnabled(i>=0&&plan.repeatKeys.containsKey(plan.issues.get(issues.convertRowIndexToModel(i))));});
        }
        actions.add(w.theme.label(plan.blocked+t(" impeditivas · "," blocking · ")+(plan.issues.size()-plan.blocked)+t(" avisos"," warnings"),12,false));audit.add(actions,BorderLayout.SOUTH);
        JScrollPane configuration=new JScrollPane(config);
        configuration.setName("analysis-configuration-scroll");
        configuration.getViewport().setBackground(w.theme.token("panel"));
        JSplitPane top=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,section(t("Configuração da análise","Analysis configuration"),configuration),section(t("Conferência dos dados","Data review"),audit));top.setResizeWeight(.36);top.setDividerLocation(.36);
        DefaultTableModel groups=w.fixed(t("Grupo","Group"),"Animal",t("Ejaculados","Ejaculates"),t("Imagens","Images"),t("Células","Cells"),t("Unidades","Units")+" · "+unitName(settings().unit));
        for(Map.Entry<List<String>,Count> e:plan.groups.entrySet())row(groups,groupName(settings().factors,e.getKey()),e.getValue());
        row(groups,t("Total único","Distinct total"),plan.total);JPanel lower=new JPanel(new BorderLayout());lower.setOpaque(false);
        JTable previewTable=w.table(groups);previewTable.setAutoCreateRowSorter(false);
        previewTable.getColumnModel().getColumn(0).setPreferredWidth(250);
        lower.add(w.scrolling(previewTable));
        JPanel controls=w.theme.stack();JButton generate=w.compact("Gerar relatório","Generate report","lucide/chart-no-axes-combined",()->generate(plan));w.emphasize(generate);generate.setEnabled(plan.ready());w.theme.append(controls,generate,11);
        w.theme.append(controls,w.theme.label(ReportAppearance.count(plan.filtered, "imagem fora pelo filtro", "imagens fora pelo filtro", "image filtered out", "images filtered out"),12,false),1);
        w.theme.append(controls,w.theme.label(ReportAppearance.count(plan.filteredCells, "célula fora pelo filtro", "células fora pelo filtro", "cell filtered out", "cells filtered out"),12,false),1);
        lower.add(controls,BorderLayout.EAST);
        JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,top,section(t("Prévia dos agrupamentos","Group preview"),lower));split.setResizeWeight(.55);root.add(split);
        return root;
    }
    void row(DefaultTableModel table,String name,Count n){table.addRow(new Object[]{name,n.animals.size(),n.samples.size(),n.images,n.cells,n.units(settings().unit)});}
    void locate(Issue i){
        CollectionWorkspace ws=w.workspace;ws.source=i.photo.source;ws.folder=i.photo.directory;ws.active=i.photo;ws.entry=i.entry;ws.selected.clear();ws.selected.add(i.photo);ws.zoom=1;
        w.tabs.setSelectedIndex(0);
    }
    void generate(AnalysisPlan plan){
        plan=new AnalysisPlan(w.data,settings(),w.fields());preview=plan;
        if(!plan.ready())return;
        for(ReportCollection.Source source:plan.projects)if(AnalysisPlan.sourceChanged(source)){invalidate();w.refresh();return;}
        if(!plan.issues.isEmpty()&&JOptionPane.showConfirmDialog(w.root,
                t("Gerar com os avisos listados? Cada parâmetro usará suas medidas válidas. IDs animais iguais entre projetos representam um único animal identificado.","Generate with the listed warnings? Each parameter uses its valid measurements. Matching animal IDs across projects represent one identified animal."),
                t("Conferência","Data review"),JOptionPane.YES_NO_OPTION)!=0)return;
        result=plan.generate();published=plan;reportMode=0;stale=false;w.tabs.setSelectedIndex(2);
    }
    String hint(){
        if(preview==null||preview.total.images==0)return t("Confira os registros incluídos e os filtros.","Review included records and filters.");
        if(preview.blocked>0)return t("Localize as pendências impeditivas na Coleção.","Locate blocking issues in Collection.");
        if(preview.validCells==0)return t("Confira a calibração e as medidas. Nenhuma célula tem medida válida.","Review scale and measurements. No cell has a valid measurement.");
        return t("Confira os grupos e gere o relatório. ","Review groups and generate the report. ")+method(settings().unit);
    }
}
