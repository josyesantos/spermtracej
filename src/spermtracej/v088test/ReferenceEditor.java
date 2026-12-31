package spermtracej.v088test;

import java.awt.*;
import java.util.*;
import javax.swing.*;
import javax.swing.event.*;
import static spermtracej.v088test.PortableProjects.t;

final class ReferenceEditor {
    static final String[][] fields={
      {"name","Nome da referência","Reference name"},{"phase","Fase experimental","Experimental phase"},
      {"authors","Autores","Authors"},{"year","Ano","Year"},{"title","Título / estudo","Title / study"},
      {"doi","DOI","DOI"},{"citation","Referência bibliográfica","Citation"},{"origin","Origem dos dados","Data source"},
      {"preparation","Preparação","Preparation"},{"measurement","Método de mensuração / eixos","Measurement method / axes"},
      {"unit","Unidade amostral","Sampling unit"},{"protocol","Protocolo / critérios de inclusão","Protocol / inclusion criteria"},
      {"notes","Observações metodológicas","Methodological notes"}};
    final ReferenceStore store=new ReferenceStore();
    final ReferenceHistory history=new ReferenceHistory(store);
    final JButton undo,redo;
    final SpermPanel theme;
    final Window owner;
    final java.util.List<String> species,stains;
    final JPanel pane=new JPanel(new BorderLayout(6,6));
    final DefaultListModel<ReferenceStore.Revision> model=new DefaultListModel<>();
    final JList<ReferenceStore.Revision> list=new JList<>(model);
    final JLabel status;
    ReferenceEditor(SpermPanel theme,Window owner,java.util.List<String> species,java.util.List<String> stains){
        this.theme=theme;this.owner=owner;this.species=species;this.stains=stains;
        status=theme.label("",12,false);pane.setBackground(theme.color(0));pane.add(status,BorderLayout.NORTH);
        list.setCellRenderer(ScientificReference.renderer());
        ScientificReference stats=new ScientificReference();
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setBackground(theme.token("panel"));list.setForeground(theme.color(2));list.setFont(theme.font(12,false));
        JPanel library=new JPanel(new BorderLayout(0,6));library.setOpaque(false);
        library.add(new JScrollPane(list));library.add(stats,BorderLayout.SOUTH);pane.add(library);JPanel buttons=new JPanel(new FlowLayout(FlowLayout.LEADING));buttons.setOpaque(false);
        JButton create=theme.icon("ref-new","Nova referência","New reference","lucide/book-plus",()->edit(null,false));
        JButton edit=theme.icon("ref-edit","Editar referência","Edit reference","lucide/pencil",()->selected(false));
        JButton copy=theme.icon("ref-copy","Duplicar referência","Duplicate reference","lucide/copy-plus",()->selected(true));
        JButton delete=theme.icon("ref-delete","Excluir referência","Delete reference","lucide/trash",()->deleteSelected(this::confirmDeletion));
        undo=theme.icon("ref-undo","Desfazer alteração de referência","Undo reference change","lucide/undo-2",()->replay(false));
        redo=theme.icon("ref-redo","Refazer alteração de referência","Redo reference change","lucide/redo-2",()->replay(true));
        for(JButton button:new JButton[]{create,edit,copy,delete,undo,redo})buttons.add(button);
        delete.setEnabled(false);
        edit.setEnabled(false);copy.setEnabled(false);
        showHistory.addActionListener(e->refresh());buttons.add(showHistory);
        JButton view=theme.icon("ref-view","Ver revisão","View revision","lucide/eye",()->{ReferenceStore.Revision r=list.getSelectedValue();if(r!=null)TransferPanel.details(owner,r);});
        view.setEnabled(false);buttons.add(view);JPanel footer=new JPanel(new GridLayout(0,1));footer.setOpaque(false);footer.add(buttons);
        JButton compare=theme.icon("compare-reference","Comparar e registrar célula selecionada","Compare and record selected cell","lucide/pencil-ruler",()->compare());
        buttons.add(compare);pane.add(footer,BorderLayout.SOUTH);
        list.addListSelectionListener(e->{ReferenceStore.Revision selected=list.getSelectedValue();
            stats.display(selected);view.setEnabled(selected!=null);delete.setEnabled(selected!=null);edit.setEnabled(selected!=null);copy.setEnabled(selected!=null);compare.setEnabled(selected!=null);
            if(selected!=null){
                for(int i=0;i<model.size();i++){
                    ReferenceStore.Revision row=model.get(i);
                    if(row.id.equals(selected.id)&&row.version>selected.version){edit.setEnabled(false);break;}
                }
                int count=0;for(String m:ReferenceStore.measures)if(selected.data.containsKey(m+".mean"))count++;
                boolean source=false;for(String k:new String[]{"citation","title","authors","origin","doi"})if(!selected.data.getProperty(k,"").trim().isEmpty())source=true;
                compare.setEnabled(count>0&&!ProfileTrail.unknownStain(selected.data.getProperty("stain")));
                compare.setToolTipText(compare.isEnabled()?t("Comparar","Compare"):t("Informe a coloração e ao menos uma média.","Provide a stain and at least one mean."));
                status.setText(ScientificReference.label(selected));status.setToolTipText(status.getText());
            }else status.setText(selectionHint());});
        compare.setEnabled(false);ProfileTheme.tree(pane,theme);refresh();
    }
    void compare(){
        ReferenceStore.Revision ref=list.getSelectedValue();if(ref==null)return;
        try{
            Properties data=ReferenceComparison.compare(theme.app,ref);
            String[] names={t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};
            Object[][] rows=new Object[4][4];
            for(int i=0;i<4;i++){
                rows[i][0]=names[i];String key=ReferenceStore.measures[i];
                rows[i][1]=data.getProperty(key+".observed","—");rows[i][2]=ref.data.getProperty(key+".mean","—");rows[i][3]=data.getProperty(key+".difference","—");
            }
            JTable table=new JTable(rows,new String[]{t("Medida","Measure"),t("Observado","Observed"),t("Média da fonte","Source mean"),t("Diferença","Difference")}){
                public boolean isCellEditable(int r,int c){return false;}
            };
            table.setBackground(theme.token("panel"));table.setForeground(theme.color(2));
            ReferenceComparison.record(store,data);
            JPanel result=new JPanel(new BorderLayout(4,4));result.add(theme.label(ref+" · #"+data.getProperty("cell"),12,true),BorderLayout.NORTH);
            table.setPreferredScrollableViewportSize(new Dimension(460,table.getRowHeight()*4));result.add(new JScrollPane(table));
            result.add(theme.label(t("Comparação descritiva registrada localmente.","Descriptive comparison recorded locally."),12,false),BorderLayout.SOUTH);
            ProfileTheme.tree(result,theme);JOptionPane.showMessageDialog(owner,result,t("Observado menos média","Observed minus mean"),JOptionPane.PLAIN_MESSAGE);
        }catch(Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage());}
    }
    private String selectionHint(){
        return model.isEmpty()?t("Nenhuma referência cadastrada.","No references registered."):
            t("Selecione uma referência para consultar, editar ou duplicar.","Select a reference to view, edit or duplicate.");
    }
    final JCheckBox showHistory=new JCheckBox(t("Histórico","History"));
    void refresh(){
        undo.setEnabled(history.canUndo());redo.setEnabled(history.canRedo());
        model.clear();
        try{for(ReferenceStore.Revision r:showHistory.isSelected()?store.all():store.current())model.addElement(r);
            status.setText(selectionHint());
        }catch(Exception ex){status.setText(ex.getMessage());}
    }
    void selectAfter(ReferenceStore.Revision r){
        refresh();
        if(r!=null)for(int i=0;i<model.size();i++){
            ReferenceStore.Revision row=model.get(i);
            if(row.id.equals(r.id)&&row.version==r.version){list.setSelectedIndex(i);list.ensureIndexIsVisible(i);break;}
        }
    }
    void replay(boolean forward){
        try{selectAfter(forward?history.redo():history.undo());}
        catch(Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage());}
    }
    void deleteSelected(java.util.function.Predicate<String> confirm){
        ReferenceStore.Revision r=list.getSelectedValue();if(r==null)return;
        String prompt=r+" · "+r.id+"\n"+t("Excluir definitivamente esta versão? Esta ação encerra o histórico de Desfazer e Refazer da janela.",
                "Permanently delete this revision? This clears the window’s undo and redo history.");
        if(!confirm.test(prompt))return;
        try{history.delete(r);selectAfter(null);}catch(Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage());}
    }
    boolean confirmDeletion(String prompt){
        return ProfileTheme.choose(owner,prompt,t("Excluir referência","Delete reference"),theme,t("Cancelar","Cancel"),t("Excluir","Delete"))==1;
    }
    void selected(boolean copy){ReferenceStore.Revision r=list.getSelectedValue();if(r!=null){
            try{if(!copy)for(ReferenceStore.Revision x:store.current())if(x.id.equals(r.id)&&x.version!=r.version){TransferPanel.details(owner,r);return;}
                edit(r,copy);
            }catch(Exception e){JOptionPane.showMessageDialog(owner,e.getMessage());}
        }}
    void row(JPanel form,String label,JComponent field){
        JLabel l=theme.label(label,12,false);l.setLabelFor(field);
        field.setForeground(theme.color(2));field.setBackground(theme.token("panel"));field.setFont(theme.font(12,false));
        GridBagConstraints c=new GridBagConstraints();c.gridx=0;c.gridy=form.getComponentCount()/2;c.anchor=GridBagConstraints.WEST;c.insets=new Insets(2,4,2,6);
        form.add(l,c);c.gridx=1;c.weightx=1;c.fill=GridBagConstraints.HORIZONTAL;form.add(field,c);
    }
    void edit(ReferenceStore.Revision old,boolean copy){
        Properties initial=old==null?new Properties():old.data;
        JPanel form=new JPanel(new GridBagLayout());form.setBackground(theme.color(0));
        JComboBox<String> sp=new JComboBox<>(species.toArray(new String[0])),st=new JComboBox<>();st.addItem("");for(String s:stains)st.addItem(s);
        if(old!=null&&!species.contains(initial.getProperty("species")))sp.addItem(initial.getProperty("species"));
        if(old!=null&&!initial.getProperty("stain","").isEmpty()&&!stains.contains(initial.getProperty("stain")))st.addItem(initial.getProperty("stain"));
        sp.setSelectedItem(initial.getProperty("species"));st.setSelectedItem(initial.getProperty("stain",""));CatalogLabels.configureStains(st);
        row(form,t("Espécie","Species"),sp);row(form,t("Coloração de origem","Source stain"),st);
        Map<String,JTextField> texts=new LinkedHashMap<>();
        for(String[] f:fields){
            JTextField field=new JTextField(initial.getProperty(f[0],""),25);texts.put(f[0],field);row(form,t(f[1],f[2]),field);
        }
        String[] measures={t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};
        String[] stats={t("Média","Mean"),t("Desvio-padrão","Standard deviation"),t("Mínimo","Minimum"),t("Máximo","Maximum"),"n"};
        for(int i=0;i<measures.length;i++)for(int j=0;j<stats.length;j++){
            String k=ReferenceStore.measures[i]+"."+ReferenceStore.stats[j];
            JTextField field=new JTextField(initial.getProperty(k,""));texts.put(k,field);row(form,measures[i]+" · "+stats[j],field);
        }
        JLabel draft=theme.label(old==null?t("Parcial permitido · sem extremos, apenas consulta","Partial allowed · review only without extremes"):old.id+" · v"+old.version,12,false);
        Runnable changed=()->draft.setText(t("Alterações ainda não salvas","Unsaved changes"));
        for(JTextField field:texts.values())field.getDocument().addDocumentListener(new DocumentListener(){
            public void changedUpdate(DocumentEvent e){changed.run();}public void insertUpdate(DocumentEvent e){changed.run();}public void removeUpdate(DocumentEvent e){changed.run();}
        });
        sp.addActionListener(e->changed.run());st.addActionListener(e->changed.run());
        JScrollPane scroll=new JScrollPane(form);Rectangle b=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        scroll.setPreferredSize(new Dimension(Math.min(590,b.width-100),Math.min(480,b.height-150)));scroll.getVerticalScrollBar().setUnitIncrement(20);
        String title=old==null?t("Nova referência","New reference"):old.toString();
        JPanel contents=new JPanel(new BorderLayout());contents.add(draft,BorderLayout.NORTH);contents.add(scroll);
        ProfileTheme.tree(contents,theme);
        editing: while(ProfileTheme.choose(owner,contents,title,theme,
                new String[]{t("Salvar versão","Save revision"),t("Fechar sem salvar","Close without saving")})==0){
            Properties p=new Properties();p.putAll(initial);
            for(Map.Entry<String,JTextField> e:texts.entrySet())p.setProperty(e.getKey(),e.getValue().getText());
            p.setProperty("species",Objects.toString(sp.getSelectedItem(),""));p.setProperty("stain",Objects.toString(st.getSelectedItem(),""));
            try{
                ReferenceStore.checked(p);
                for(ReferenceStore.Revision existing:store.all()){
                    if(old!=null && !copy && existing.id.equals(old.id))continue;
                    if(!p.getProperty("species").equals(existing.data.getProperty("species")))continue;
                    if(p.getProperty("name").trim().equalsIgnoreCase(existing.data.getProperty("name").trim()) &&
                       p.getProperty("phase").trim().equalsIgnoreCase(existing.data.getProperty("phase","").trim())){
                        if(JOptionPane.showConfirmDialog(owner,t("Já existe nome e fase semelhantes. Criar registro distinto?","Similar name and phase already exist. Save a distinct record?"),title,JOptionPane.YES_NO_OPTION)!=0)continue editing;
                        break;
                    }
                }
                if(old!=null&&!copy&&ProfileTheme.confirm(owner,t("Salvar como nova revisão e preservar a anterior?","Save as a new revision and retain the previous one?"),title,theme)!=0)continue editing;
                selectAfter(history.save(old,copy,p,list.getSelectedValue()));
                return;
            }catch(Exception ex){JOptionPane.showMessageDialog(owner,ex.getMessage(),title,JOptionPane.ERROR_MESSAGE);}
        }
    }
}
