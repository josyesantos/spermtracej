package spermtracej.v088test;

import java.awt.*;
import java.io.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.*;
import ij.ImagePlus;

final class ReportsWindow {
    final SpermPanel theme;
    final JPanel root=new JPanel(new BorderLayout(8,8));
    final JTabbedPane tabs=new JTabbedPane();
    ReportCollection data=new ReportCollection();
    final ReportFolders imageFolders=new ReportFolders(),metaFolders=new ReportFolders();
    File collectionFile;
    JFrame frame;
    ReportCollection.Source filter;
    final AnalysisWorkspace analysis=new AnalysisWorkspace(this);
    boolean refreshing, dirty;
    final String[] pt={"Espécie","Animal","Grupo","Tratamento","Fase","Data da coleta","Ejaculado","Coloração","Perfil","Morfotipo"};
    final String[] en={"Species","Animal","Group","Treatment","Stage","Collection date","Ejaculate","Stain","Profile","Morphotype"};
    String t(String a,String b){return theme.t(a,b);}
    String lastTheme;
    String[] fields(){return UiText.english?en:pt;}
    final JPanel header=new JPanel(new BorderLayout(8,4));
    final JPanel bottom=new JPanel(new BorderLayout(4,4));
    int section;
    JLabel state, guidance;
    JPanel guidanceCard;
    int guidanceTab;
    String nextStep(int tab){
        if(workspace!=null && workspace.editing && workspace.hasDraft.getAsBoolean())
            return t("Use Aplicar para confirmar a edição dos metadados.","Use Apply to confirm the metadata edits.");
        if(tab==0 && dirty)
            return t("Salve a coleção para guardar as alterações aplicadas.","Save the collection to keep the applied changes.");
        if(data.sources.isEmpty() && tab==0)return "";
        if(data.sources.isEmpty() && tab==1)
            return t("Use Adicionar projetos na aba Coleção.","Use Add projects in the Collection tab.");
        if(tab==0)
            return t("Revise as imagens e os metadados da coleção.","Review collection images and metadata.");
        if(tab==1){
            if(analysis.stale && analysis.preview!=null && analysis.preview.ready())
                return t("Use Gerar relatório para atualizar o resultado.","Use Generate report to update the result.");
            return analysis.hint();
        }
        if(analysis.stale)
            return t("Relatório desatualizado. Na aba Análise, use Gerar relatório.","Report out of date. Use Generate report in Analysis.");
        if(analysis.published==null)
            return t("Na aba Análise, use Gerar relatório para criar o resultado.","In Analysis, use Generate report to create the result.");
        return t("Confira as medidas e as células representativas antes de exportar.","Review measurements and representative cells before exporting.");
    }
    ReportsWindow(SpermPanel theme){
        this.theme=theme;
        tabs.setUI(new ReportAppearance.Tabs(theme));
        root.setBorder(BorderFactory.createEmptyBorder(8,10,6,10));
        root.add(header,BorderLayout.NORTH);root.add(tabs);root.add(bottom,BorderLayout.SOUTH);
        tabs.addChangeListener(e->{if(refreshing)return;
            if(workspace!=null&&!workspace.finishEditor()){
                refreshing=true;try{tabs.setSelectedIndex(0);}finally{refreshing=false;}return;
            }refresh();});
        refresh();
    }
    void status(){
        if(guidance!=null){
            String tip=nextStep(guidanceTab);
            guidance.setText(tip);
            if(guidanceCard!=null)guidanceCard.setVisible(!tip.isEmpty());
        }
        if(state==null)return;
        String name=collectionFile==null?t("Coleção sem nome","Untitled collection"):collectionFile.getName();
        state.setText(name+"  ·  "+(workspace!=null&&workspace.editing&&workspace.hasDraft.getAsBoolean()?t("Edição por aplicar","Unapplied edits"):dirty?t("Alterações pendentes","Unsaved changes"):
            collectionFile==null?t("Nova","New"):t("Salva","Saved")));
        state.setToolTipText(collectionFile==null?name:collectionFile.getAbsolutePath());
    }
    JButton compact(String pt,String en,String icon,Task task){
        JButton b=button(t(pt,en),task);b.setIcon(new PanelIcon(icon));
        b.setPreferredSize(null);return b;
    }
    void emphasize(JButton button){
        button.putClientProperty("reportPrimary",Boolean.TRUE);
        button.setFont(theme.font(13,true));
        button.setRolloverEnabled(true);
    }
    JButton appearanceAnchor;
    void showAppearance(){
        JPopupMenu menu=theme.buildAppearancePopup();
        menu.show(appearanceAnchor,appearanceAnchor.getWidth()-menu.getPreferredSize().width,-menu.getPreferredSize().height);
    }
    void shell(int selected){
        header.removeAll();bottom.removeAll();header.setOpaque(false);bottom.setOpaque(false);
        JPanel identity=bar();identity.add(theme.brandMark());
        JPanel title=theme.stack();title.add(theme.label(t("Relatórios Morfométricos","Morphometric Reports"),16,true));
        title.add(theme.releaseLabel());identity.add(title);
        header.add(identity,BorderLayout.WEST);
        state=theme.label("",13,true);state.setHorizontalAlignment(SwingConstants.RIGHT);status();header.add(state,BorderLayout.CENTER);
        JPanel management=management();
        JButton reset=theme.icon("restore-settings","Restaurar visualização","Restore view","lucide/rotate-ccw",this::resetView);
        management.add(reset);header.add(management,BorderLayout.SOUTH);
        guidanceTab=selected;
        guidance=theme.label(nextStep(selected),13,true);
        guidanceCard=theme.guidance(guidance,false);
        guidanceCard.setVisible(!guidance.getText().isEmpty());
        bottom.add(guidanceCard,BorderLayout.CENTER);
        JPanel foot=new JPanel(new BorderLayout());foot.setOpaque(false);
        JPanel left=bar();left.add(compact("English","Português (BR)","lucide/globe",theme::toggleLanguage));foot.add(theme.footerControls(left,GridBagConstraints.WEST),BorderLayout.WEST);
        JPanel right=bar();right.setLayout(new FlowLayout(FlowLayout.RIGHT,3,0));
        JButton appearance=theme.icon("report-appearance","Aparência","Appearance","lucide/palette",this::showAppearance);
        appearanceAnchor=appearance;right.add(appearance);
        right.add(theme.icon("report-info","Informações","Information","lucide/info",
            ()->AboutDialog.show(theme,frame,true)));
        foot.add(theme.footerControls(right,GridBagConstraints.EAST),BorderLayout.EAST);bottom.add(foot,BorderLayout.SOUTH);
    }
    CollectionWorkspace workspace;
    JPanel collection(){
        if(workspace==null)workspace=new CollectionWorkspace(this);
        return workspace.build();
    }
    void open(){frame=new JFrame(t("Relatório Morfométrico","Morphometric Report"));PluginWindowIcon.apply(frame);frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosing(java.awt.event.WindowEvent e){if(discard()){rememberWindowSize();frame.dispose();}}});
        frame.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){workspace.release();}});frame.setContentPane(root);Rectangle s=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();frame.setSize(preferredWindowSize(s));frame.setLocationRelativeTo(null);frame.setVisible(true);lastTheme=theme.themeSignature();
        javax.swing.Timer timer=new javax.swing.Timer(400,e->{if(!lastTheme.equals(theme.themeSignature())){lastTheme=theme.themeSignature();frame.setTitle(t("Relatório Morfométrico","Morphometric Report"));refresh();}});timer.start();
        frame.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosed(java.awt.event.WindowEvent e){timer.stop();}});}
    Dimension preferredWindowSize(Rectangle bounds){
        int fallbackW=Math.max(1,(int)Math.round(bounds.width*.85)),fallbackH=Math.max(1,(int)Math.round(bounds.height*.85));
        int savedW=(int)ij.Prefs.get("asma.sperm.reports.width",0),savedH=(int)ij.Prefs.get("asma.sperm.reports.height",0);
        if(savedW<=0||savedH<=0)return new Dimension(fallbackW,fallbackH);
        return new Dimension(Math.max(1,Math.min(bounds.width,savedW)),Math.max(1,Math.min(bounds.height,savedH)));
    }
    void rememberWindowSize(){
        if(frame==null)return;
        ij.Prefs.set("asma.sperm.reports.width",frame.getWidth());ij.Prefs.set("asma.sperm.reports.height",frame.getHeight());
    }
    boolean discard(){return (workspace==null||workspace.finishEditor())&&(!dirty||JOptionPane.showConfirmDialog(root,t("Descartar alterações da coleção?","Discard collection changes?"),t("Coleção","Collection"),JOptionPane.YES_NO_OPTION)==0);}
    interface Task{void run()throws Exception;}
    JButton button(String label,Task r){JButton button=theme.action("report-"+label,label,null,false,()->{try{r.run();}catch(Exception e){JOptionPane.showMessageDialog(root,e.getMessage());}});button.setPreferredSize(null);return button;}
    JPanel bar(){JPanel p=new JPanel(new FlowLayout(FlowLayout.LEFT,6,3));p.setOpaque(false);return p;}
    JPanel page(){JPanel p=new JPanel(new BorderLayout(8,8));p.setBackground(theme.token("panel"));p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(theme.token("border"),1,true),BorderFactory.createEmptyBorder(10,10,10,10)));return p;}
    JTable table(DefaultTableModel m){JTable table=ReportAppearance.table(m);table.setAutoCreateRowSorter(true);table.setFont(theme.font(13,false));table.setForeground(theme.color(2));table.setBackground(theme.token("panel"));table.setRowHeight(26);table.getTableHeader().setReorderingAllowed(false);table.putClientProperty("terminateEditOnFocusLost",true);return table;}
    JScrollPane scrolling(JTable table){
        JScrollPane pane=new JScrollPane(table);pane.setColumnHeaderView(table.getTableHeader());
        pane.getViewport().setBackground(theme.token("panel"));table.getTableHeader().setFont(theme.font(12,true));
        table.getTableHeader().setBackground(theme.color(1));table.getTableHeader().setForeground(theme.color(2));return pane;
    }
    DefaultTableModel fixed(String... headers){return new DefaultTableModel(headers,0){public boolean isCellEditable(int r,int c){return false;}};}
    JFileChooser chooser(String ext){JFileChooser f=new JFileChooser();f.setFileFilter("morfproj".equals(ext)?PortableProjects.FILTER:new FileNameExtensionFilter("*."+ext,ext));f.setAcceptAllFileFilterUsed(false);return f;}
    void refresh(){
        if(workspace!=null&&!workspace.finishEditor())return;
        imageFolders.picked.removeIf(p->!data.sources.contains(p.source));metaFolders.picked.removeIf(p->!data.sources.contains(p.source));
        refreshing=true;int selected=Math.max(0,tabs.getSelectedIndex());tabs.removeAll();
        tabs.addTab(t("Coleção","Collection"),collection());
        tabs.addTab(t("Análise","Analysis"),selected==1?analysis.panel():new JPanel());
        tabs.addTab(t("Relatório","Report"),selected==2&&analysis.published!=null?new ReportView(this).panel():pendingReport());
        shell(selected);
        tabs.setOpaque(true);tabs.setBackground(theme.color(0));tabs.setForeground(theme.color(2));
        for(int i=0;i<tabs.getTabCount();i++){
            JLabel label=theme.label(tabs.getTitleAt(i),13,true);
            label.setOpaque(false);
            label.setBorder(BorderFactory.createEmptyBorder(4,9,4,9));tabs.setTabComponentAt(i,label);
        }
        tabs.setSelectedIndex(selected);tabs.setFont(theme.font(13,true));root.setBackground(theme.color(0));refreshing=false;root.revalidate();root.repaint();
    }
    JPanel pendingReport(){
        JPanel panel=page();panel.add(theme.label(analysis.stale?t("A coleção/configuração foi modificada. Atualize o relatório na aba Análise.","The collection/settings changed. Generate an updated report in Analysis."):t("Gere o relatório na aba Análise com a configuração atual.","Generate the report in Analysis using the current settings."),14,true),BorderLayout.NORTH);return panel;
    }
    void restore(){
        String[] options={t("Restaurar seleção","Restore selection"),t("Restaurar metadados","Restore metadata"),t("Cancelar","Cancel")};
        int choice=JOptionPane.showOptionDialog(root,"",t("Restaurar dados","Restore data"),JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,options,options[2]);
        if(choice!=0&&choice!=1)return;
        String msg=choice==0?t("Restaurar a seleção inicial de projetos, pastas, imagens e células aceitas, mantendo uma ocorrência por imagem duplicada?","Restore initial project, folder, image and accepted cell selections, keeping one occurrence per duplicate image?"):
            t("Remover os metadados atribuídos nesta coleção, inclusive padrões de pasta, projeto e ordem de fases?","Remove collection metadata, including folder and project defaults and stage order?");
        String[] confirm={options[choice],options[2]};
        if(JOptionPane.showOptionDialog(root,msg,options[choice],JOptionPane.DEFAULT_OPTION,JOptionPane.WARNING_MESSAGE,
                null,confirm,confirm[1])!=0)return;
        if(choice==0)data.resetSelection();else data.resetMetadata();changed();
    }
    void resetView(){
        if(!workspace.finishEditor())return;
        if(workspace!=null)workspace.reset();filter=null;section=0;imageFolders.divider=metaFolders.divider=230;imageFolders.grouped=metaFolders.grouped=true;
        imageFolders.picked.clear();metaFolders.picked.clear();
        if(frame!=null){
            Rectangle bounds=frame.getGraphicsConfiguration().getBounds();
            Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(frame.getGraphicsConfiguration());
            frame.setExtendedState(Frame.NORMAL);
            Rectangle usable=new Rectangle(bounds.x+insets.left,bounds.y+insets.top,Math.max(1,bounds.width-insets.left-insets.right),Math.max(1,bounds.height-insets.top-insets.bottom));
            frame.setSize(Math.max(1,(int)Math.round(usable.width*.85)),Math.max(1,(int)Math.round(usable.height*.85)));frame.setLocationRelativeTo(null);rememberWindowSize();
        }
        refresh();
    }
    void changed(){analysis.invalidate();dirty=true;refresh();}
    void addProjects(){if(!workspace.finishEditor())return;JFileChooser f=chooser("morfproj");f.setMultiSelectionEnabled(true);if(f.showOpenDialog(root)!=0)return;
            File[] chosen=f.getSelectedFiles();
            JDialog progress=new JDialog(frame,t("Lendo projetos","Reading projects"),Dialog.ModalityType.DOCUMENT_MODAL);PluginWindowIcon.apply(progress);progress.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            JProgressBar indicator=new JProgressBar();indicator.setIndeterminate(true);progress.add(indicator);progress.pack();progress.setLocationRelativeTo(frame);
            ReportCollection staging=new ReportCollection();staging.sources.addAll(data.sources);int initial=staging.sources.size();
            new SwingWorker<Void,Void>(){final List<String> errors=new ArrayList<>();
                protected Void doInBackground(){for(File file:chosen)try{staging.add(file);}catch(Exception ex){errors.add(file.getName()+" · "+ex.getMessage());}return null;}
                protected void done(){data.sources.addAll(staging.sources.subList(initial,staging.sources.size()));if(staging.sources.size()>initial){analysis.invalidate();dirty=true;}progress.dispose();refresh();if(!errors.isEmpty())JOptionPane.showMessageDialog(root,String.join("\n",errors));}
            }.execute();progress.setVisible(true);
    }
    JPanel management(){
        JPanel files=bar();
        files.add(compact("Nova coleção","New collection","lucide/file-plus",()->{if(discard()){analysis.invalidate();analysis.stale=false;data=new ReportCollection();collectionFile=null;dirty=false;filter=null;refresh();}}));
        files.add(compact("Abrir coleção","Open collection","lucide/file-input",()->{JFileChooser f=chooser("morfcol");if(f.showOpenDialog(root)!=0||!discard())return;File src=f.getSelectedFile();
            JDialog progress=new JDialog(frame,t("Abrindo coleção","Opening collection"),Dialog.ModalityType.DOCUMENT_MODAL);PluginWindowIcon.apply(progress);
            progress.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);JProgressBar loading=new JProgressBar();loading.setIndeterminate(true);
            progress.add(loading);progress.pack();progress.setLocationRelativeTo(frame);
            new SwingWorker<ReportCollection,Void>(){
                protected ReportCollection doInBackground()throws Exception{
                    CollectionRecovery recovery=new CollectionRecovery(src);
                    return recovery.found()==recovery.links.size()?recovery.open():recovery.recover(ReportsWindow.this,progress);
                }
                protected void done(){progress.dispose();try{ReportCollection loaded=get();if(loaded==null)return;data=loaded;analysis.invalidate();analysis.stale=false;collectionFile=src;filter=null;dirty=data.relocated;refresh();}
                    catch(Exception ex){JOptionPane.showMessageDialog(root,ex.getCause()==null?ex.getMessage():ex.getCause().getMessage());}}
            }.execute();progress.setVisible(true);}));
        files.add(compact("Salvar","Save","lucide/save",()->save(false)));files.add(compact("Salvar como","Save as","lucide/save-all",()->save(true)));
        return files;
    }
    void save(boolean as)throws Exception{status();File target=collectionFile;if(as||target==null){JFileChooser f=chooser("morfcol");if(f.showSaveDialog(root)!=0)return;target=f.getSelectedFile();if(!target.getName().toLowerCase(Locale.ROOT).endsWith(".morfcol"))target=new File(target+".morfcol");
        if(target.exists()&&JOptionPane.showConfirmDialog(root,t("Substituir coleção?","Replace collection?"),target.getName(),JOptionPane.YES_NO_OPTION)!=0)return;}
        try{data.save(target);}catch(Exception error){
            dirty=true;status();throw new IOException(t("Falha ao salvar a coleção","Collection save failed")+" · "+error.getMessage(),error);
        }
        collectionFile=target;dirty=false;status();}
    List<ReportCollection.Photo> ordered(ReportCollection.Source filter,boolean grouped){
        List<ReportCollection.Photo> list=data.ordered(filter);
        if(grouped)list.sort(Comparator.comparingInt((ReportCollection.Photo p)->data.sources.indexOf(p.source))
            .thenComparing(p->p.directory,Sperm_Morphometry::compareNaturalNames));
        return list;
    }
    JPanel images(){
        JPanel p=page(),tools=bar(),actions=bar();List<ReportCollection.Photo> list=ordered(filter,imageFolders.grouped);
        JComboBox<Object> source=new JComboBox<>();source.addItem(t("Todos os projetos","All projects"));for(Object s:data.sources)source.addItem(s);if(filter!=null)source.setSelectedItem(filter);
        source.addActionListener(e->{filter=source.getSelectedIndex()==0?null:(ReportCollection.Source)source.getSelectedItem();refresh();});tools.add(source);
        DefaultTableModel m=new DefaultTableModel(new String[]{t("Incluir","Include"),t("Imagem","Image"),t("Projeto","Project"),t("Aceitas","Accepted"),t("Incluídas","Included"),"µm/px",t("Origem da calibração","Calibration source")},0){
            public Class<?> getColumnClass(int c){return c==0?Boolean.class:Object.class;}public boolean isCellEditable(int r,int c){return c==0;}};
        for(ReportCollection.Photo im:list)m.addRow(new Object[]{im.included,im.name,im.source,im.accepted.size(),im.cells(),Double.isFinite(im.scale)?String.format(UiText.english?Locale.US:new Locale("pt","BR"),"%.6f",im.scale):"—",im.origin.label(UiText.english)});
        JTable table=table(m);natural(table,1);
        table.getColumnModel().getColumn(6).setPreferredWidth(165);
        table.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable tbl,Object val,boolean sel,boolean focus,int row,int col){
                super.getTableCellRendererComponent(tbl,val,sel,focus,row,col);
                ReportCollection.Photo p=list.get(tbl.convertRowIndexToModel(row));String k="job."+p.index+".";
                setToolTipText(t("Individual","Individual")+" "+p.source.original.getProperty(k+"confirmed","—")+" · "+t("Lote","Batch")+" "+p.source.original.getProperty("shared","—")+" · "+t("Pixel gravado","Stored pixel")+" "+p.source.original.getProperty(k+"pixelWidth","—")+" × "+p.source.original.getProperty(k+"pixelHeight","—")+" "+p.source.original.getProperty(k+"unit",""));
                return this;
            }
        });m.addTableModelListener(e->{if(e.getColumn()==0){data.include(list.get(e.getFirstRow()),Boolean.TRUE.equals(m.getValueAt(e.getFirstRow(),0)));analysis.invalidate();dirty=true;SwingUtilities.invokeLater(()->refresh());}});
        for(boolean include:new boolean[]{true,false})actions.add(button(include?t("Incluir","Include"):t("Excluir","Exclude"),()->{int[] sel=table.getSelectedRows();if(sel.length==0){for(ReportCollection.Photo im:list)data.include(im,include);}else for(int r:sel)data.include(list.get(table.convertRowIndexToModel(r)),include);changed();}));
        actions.add(theme.secondaryLabel(t("Sem seleção: aplicar a todas","No selection: apply to all"),12,false));
        actions.add(button(t("Células","Cells"),()->{if(table.getSelectedRow()<0)return;ReportCollection.Photo im=list.get(table.convertRowIndexToModel(table.getSelectedRow()));JPanel choices=new JPanel(new GridLayout(0,4));Map<Integer,JCheckBox> boxes=new LinkedHashMap<>();for(int key:im.accepted.keySet()){JCheckBox b=new JCheckBox("#"+im.accepted.get(key),!im.excluded.contains(key));choices.add(b);boxes.put(key,b);}
            JScrollPane scroll=new JScrollPane(choices);scroll.setPreferredSize(new Dimension(420,220));if(JOptionPane.showConfirmDialog(root,scroll,im.name,JOptionPane.OK_CANCEL_OPTION)==0){im.excluded.clear();for(int key:boxes.keySet())if(!boxes.get(key).isSelected())im.excluded.add(key);changed();}}));
        actions.add(button(t("Miniatura","Thumbnail"),()->{if(table.getSelectedRow()<0)return;ReportCollection.Photo im=list.get(table.convertRowIndexToModel(table.getSelectedRow()));Sperm_Morphometry.Job job=new Sperm_Morphometry.Job(im.name);job.embeddedProject=im.source.file;job.embeddedEntry=ProjetoSapajus.imageKey(im.index);String prefix="job."+im.index+".";job.width=Integer.parseInt(im.source.original.getProperty(prefix+"width"));job.height=Integer.parseInt(im.source.original.getProperty(prefix+"height"));ImagePlus image=Sperm_Morphometry.loadJobImage(job);if(image==null)throw new IOException(im.name);try{ImageIcon icon=new ImageIcon(image.getBufferedImage().getScaledInstance(320,-1,Image.SCALE_SMOOTH));JOptionPane.showMessageDialog(root,new JLabel(icon),im.name,JOptionPane.PLAIN_MESSAGE);}finally{image.flush();}}));
        p.add(tools,BorderLayout.NORTH);p.add(imageFolders.view(this,list,table,false));p.add(actions,BorderLayout.SOUTH);return p;
    }
    @SuppressWarnings("unchecked")
    void natural(JTable table,int column){
        TableRowSorter<TableModel> sorter=(TableRowSorter<TableModel>)table.getRowSorter();
        sorter.setComparator(column,(a,b)->Sperm_Morphometry.compareNaturalNames(a.toString(),b.toString()));
    }
    List<ReportCollection.Photo> selected(JTable table,List<ReportCollection.Photo> rows){
        List<ReportCollection.Photo> selection=new ArrayList<>();
        for(int r:table.getSelectedRows())selection.add(rows.get(table.convertRowIndexToModel(r)));
        return selection;
    }
    void batch(List<ReportCollection.Photo> images){
        if(images.isEmpty()){JOptionPane.showMessageDialog(root,t("Selecione imagens na tabela.","Select images in the table."));return;}
        JPanel form=new JPanel(new GridLayout(0,2,6,4));
        int[] fields={0,7,1,3,4,2,5,6,8,9};Map<Integer,JComponent> inputs=new LinkedHashMap<>();
        Map<Integer,JCheckBox> enabled=new HashMap<>();
        for(int i:fields){
            JCheckBox use=new JCheckBox(fields()[i]);JComponent input;
            if(i==4){
                LinkedHashSet<String> phases=new LinkedHashSet<>(Arrays.asList(UiText.english?ReportCollection.phaseEN:ReportCollection.phasePT));
                phases.addAll(data.phases);for(ReportCollection.Photo photo:data.photos())if(!photo.value(4).isEmpty())phases.add(photo.value(4));
                JComboBox<String> combo=new JComboBox<>(phases.toArray(new String[0]));combo.setEditable(true);
                String custom=t("Personalizada…","Custom…");combo.addItem(custom);combo.setSelectedItem("");
                combo.addActionListener(e->{if(custom.equals(combo.getSelectedItem())){combo.setSelectedItem("");combo.getEditor().getEditorComponent().requestFocusInWindow();}});
                input=combo;
            }else input=new JTextField(18);
            input.setEnabled(false);use.addActionListener(e->input.setEnabled(use.isSelected()));
            enabled.put(i,use);inputs.put(i,input);form.add(use);form.add(input);
        }
        if(JOptionPane.showConfirmDialog(root,form,ReportAppearance.count(images.size(),"imagem selecionada","imagens selecionadas","selected image","selected images"),JOptionPane.OK_CANCEL_OPTION)!=0)return;
        Map<Integer,String> edits=new LinkedHashMap<>();
        for(int i:fields)if(enabled.get(i).isSelected()){
            JComponent input=inputs.get(i);
            String value=input instanceof JTextField?((JTextField)input).getText():String.valueOf(((JComboBox<?>)input).getEditor().getItem());
            edits.put(i,value.trim());
        }
        int replace=0;
        for(ReportCollection.Photo photo:images)for(int i:edits.keySet())if(photo.overrides[i]!=null&&!photo.overrides[i].equals(edits.get(i)))replace++;
        if(replace>0 && JOptionPane.showConfirmDialog(root,replace+" "+t("valores individuais serão substituídos. Continuar?","individual values will be replaced. Continue?"),"",JOptionPane.YES_NO_OPTION)!=0)return;
        for(ReportCollection.Photo photo:images)for(int i:edits.keySet())photo.overrides[i]=edits.get(i).isEmpty()?null:edits.get(i);
        if(edits.containsKey(4)&&!edits.get(4).isEmpty()&&!data.phases.contains(edits.get(4))&&!Arrays.asList(ReportCollection.phasePT).contains(edits.get(4))&&!Arrays.asList(ReportCollection.phaseEN).contains(edits.get(4)))data.phases.add(edits.get(4));
        if(!edits.isEmpty())changed();
    }
    void phaseOrder(){
        List<String> used=new ArrayList<>(data.phases);
        for(String phase:data.phaseOrder())if(!used.contains(phase))for(ReportCollection.Photo p:data.photos())if(phase.equals(p.value(4))){used.add(phase);break;}
        JTextArea order=new JTextArea(String.join("\n",used),9,28);
        if(JOptionPane.showConfirmDialog(root,new JScrollPane(order),t("Uma fase por linha, na ordem experimental","One stage per line in experimental order"),JOptionPane.OK_CANCEL_OPTION)!=0)return;
        Set<String> seq=new LinkedHashSet<>();for(String line:order.getText().split("\\R"))if(!line.trim().isEmpty())seq.add(line.trim());
        data.phases.clear();data.phases.addAll(seq);changed();
    }
    JPanel metadata(){
        JPanel p=page(),actions=bar();List<ReportCollection.Photo> list=ordered(null,metaFolders.grouped);String[] headers=new String[12];headers[0]=t("Projeto","Project");headers[1]=t("Imagem","Image");System.arraycopy(fields(),0,headers,2,10);
        DefaultTableModel m=new DefaultTableModel(headers,0){public boolean isCellEditable(int r,int c){return c>=2;}};
        for(ReportCollection.Photo im:list){Object[] row=new Object[12];row[0]=im.source;row[1]=im.name;for(int j=0;j<10;j++)row[j+2]=im.value(j);m.addRow(row);}
        JTable table=table(m);natural(table,1);table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        for(int i=0;i<12;i++)table.getColumnModel().getColumn(i).setPreferredWidth(i==1?210:135);
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable tbl,Object value,boolean selected,boolean focus,int r,int c){
                super.getTableCellRendererComponent(tbl,value,selected,focus,r,c);
                int field=tbl.convertColumnIndexToModel(c)-2;ReportCollection.Photo photo=list.get(tbl.convertRowIndexToModel(r));
                if(field>=0){setText(CatalogLabels.display(field,photo.value(field),UiText.english));String dir=photo.inheritedFolder(field);
                    setToolTipText(photo.overrides[field]!=null?t("Definido individualmente","Image override"):dir!=null?t("Herdado da pasta ","Inherited from folder ")+dir:t("Herdado do projeto","Inherited from project"));}else setToolTipText(null);
                setFont(tbl.getFont().deriveFont(field>=0 && photo.overrides[field]==null?Font.ITALIC:Font.PLAIN));return this;
            }
        });
        m.addTableModelListener(e->{int j=e.getColumn()-2;if(j>=0){ReportCollection.Photo im=list.get(e.getFirstRow());String value=String.valueOf(m.getValueAt(e.getFirstRow(),j+2)).trim();im.overrides[j]=value.isEmpty()?null:value;analysis.invalidate();dirty=true;status();}});
        actions.add(button(t("Atribuir metadados em lote","Assign metadata in bulk"),()->batch(selected(table,list))));
        actions.add(button(t("Definir padrão do projeto","Set project default"),()->{
            if(data.sources.isEmpty())return;
            JComboBox<ReportCollection.Source> source=new JComboBox<>(data.sources.toArray(new ReportCollection.Source[0]));
            JComboBox<String> field=new JComboBox<>(fields());JTextField value=new JTextField(18);
            Runnable current=()->value.setText(((ReportCollection.Source)source.getSelectedItem()).defaults[field.getSelectedIndex()]);
            source.addActionListener(e->current.run());field.addActionListener(e->current.run());current.run();
            JPanel form=new JPanel(new GridLayout(0,1,2,4));form.add(source);form.add(field);form.add(value);
            if(JOptionPane.showConfirmDialog(root,form,t("Definir padrão do projeto","Set project default"),JOptionPane.OK_CANCEL_OPTION)==0){
                ReportCollection.Source selected=(ReportCollection.Source)source.getSelectedItem();
                int i=field.getSelectedIndex();String typed=value.getText().trim();
                selected.defaults[i]=typed.isEmpty()&&ReportCollection.importedField(i)?null:typed;
                selected.legacyBlank.remove(i);changed();}
        }));
        actions.add(button(t("Ordem das fases","Stage order"),this::phaseOrder));
        p.add(theme.secondaryLabel(t("Prioridade por campo: imagem → subpasta → pasta → projeto. Itálico indica herança.","Field priority: image → subfolder → folder → project. Italics indicate inheritance."),13,false),BorderLayout.NORTH);p.add(metaFolders.view(this,list,table,true));p.add(actions,BorderLayout.SOUTH);return p;
    }
    JPanel grouping(boolean summary){
        JPanel p=page(),top=bar();if(!summary){JComboBox<String> r=new JComboBox<>(fields()),c=new JComboBox<>();c.addItem(t("Nenhuma","None"));for(String field:fields())c.addItem(field);r.setSelectedIndex(data.row);c.setSelectedIndex(data.column+1);
        r.addActionListener(e->{data.row=r.getSelectedIndex();if(data.column==data.row)data.column=-1;changed();});c.addActionListener(e->{data.column=c.getSelectedIndex()-1;if(data.column==data.row)data.column=-1;changed();});
        top.add(theme.label(t("Linhas","Rows"),13,true));top.add(r);top.add(theme.label(t("Colunas","Columns"),13,true));top.add(c);}
        else top.add(theme.label(t("Resumo da seleção","Selection summary")+" · "+data.sources.size()+" "+t("projeto(s)","project(s)"),16,true));
        String missing=t("Sem informação","Missing");DefaultTableModel m=fixed(fields()[data.row],data.column<0?"—":fields()[data.column],t("Imagens","Images"),t("Células aceitas","Accepted cells"),t("Animais identificados","Known animals"),t("Ejaculados identificados","Known ejaculates"));
        for(Map.Entry<List<String>,ReportCollection.Count> entry:data.groups().entrySet()){List<String> k=entry.getKey();ReportCollection.Count n=entry.getValue();m.addRow(new Object[]{k.get(0).isEmpty()?missing:CatalogLabels.display(data.row,k.get(0),UiText.english),data.column<0?"—":k.get(1).isEmpty()?missing:CatalogLabels.display(data.column,k.get(1),UiText.english),n.images,n.cells,n.animals.size(),n.samples.size()});}
        p.add(top,BorderLayout.NORTH);p.add(scrolling(table(m)));p.add(theme.secondaryLabel(t("Confira as estatísticas e as células observadas na aba Relatório.","See statistics and observed cells on the Report tab."),12,false),BorderLayout.SOUTH);return p;
    }
}
