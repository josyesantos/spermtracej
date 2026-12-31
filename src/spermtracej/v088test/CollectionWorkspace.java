package spermtracej.v088test;

import ij.ImagePlus;
import ij.gui.Roi;
import ij.gui.ShapeRoi;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.tree.*;
import static spermtracej.v088test.ReportCollection.*;

/** Read-only image review. All editing actions address collection objects, never source files. */
final class CollectionWorkspace {
    final ReportsWindow w;
    Source source;
    String folder;
    Photo active;
    Integer entry;
    final List<Photo> selected=new ArrayList<>();
    List<Photo> sequence=Collections.emptyList();
    JPanel center,properties,propHeader;
    boolean editing,restoringSelection;
    java.util.function.BooleanSupplier hasDraft=()->false, commitDraft=()->true;
    boolean finishEditor(){
        if(editing && hasDraft.getAsBoolean()){
            String[] buttons={t("Aplicar","Apply"),t("Descartar","Discard"),t("Continuar editando","Keep editing")};
            int decision=JOptionPane.showOptionDialog(w.root,t("Aplicar a edição de metadados antes de continuar?","Apply metadata edits before continuing?"),
                t("Metadados","Metadata"),JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,buttons,buttons[0]);
            if(decision==0){if(!commitDraft.getAsBoolean())return false;}
            else if(decision!=1)return false;
        }
        if(editing){editing=false;props();}return true;
    }

    JSplitPane left,right;
    double leftRatio=.22,rightRatio=.57;
    JTree tree;
    JList<Photo> gallery;
    boolean outlines=true,ids=true,pointer=true,expanded;
    double zoom=1;
    BufferedImage original;
    Photo loaded;
    SwingWorker<?,?> photoWorker,thumbWorker;
    final Map<Photo,ImageIcon> thumbs=new LinkedHashMap<Photo,ImageIcon>(96,.75f,true){
        protected boolean removeEldestEntry(Map.Entry<Photo,ImageIcon> e){return size()>96;}
    };
    final Set<Photo> failed=new HashSet<>();
    CollectionWorkspace(ReportsWindow window){w=window;}
    String t(String pt,String en){return w.t(pt,en);}
    void reset(){leftRatio=.22;rightRatio=.57;expanded=false;zoom=1;}
    void release(){
        if(photoWorker!=null)photoWorker.cancel(true);
        if(thumbWorker!=null)thumbWorker.cancel(true);
        gallery=null;
        original=null;loaded=null;thumbs.clear();failed.clear();
    }
    // Artwork is explicit. Never infer the icon from a component ID.
    JButton icon(String pt,String en,String symbol,String artwork,Runnable r){return w.theme.icon("collection-"+symbol,pt,en,artwork,r::run);}
    JPanel panel(){JPanel p=new JPanel(new BorderLayout(3,3));p.setBackground(w.theme.token("panel"));return p;}
    JPanel section(String title,Component body){
        JPanel p=panel();JLabel label=w.theme.label(title,13,true);label.setOpaque(true);
        label.setBackground(w.theme.token("panel"));label.setBorder(BorderFactory.createEmptyBorder(4,7,2,7));
        p.add(label,BorderLayout.NORTH);p.add(body);return p;
    }
    static String leaf(String s){return s.substring(s.lastIndexOf('/')+1);}
    static boolean branchIncluded(Branch branch){
        if(!branch.source.included)return false;
        if(branch.path==null)return true;
        for(String blocked:branch.source.blockedFolders)
            if(blocked.isEmpty()||under(branch.path,blocked))return false;
        return true;
    }
    static boolean under(String path,String dir){return path.equals(dir)||!dir.isEmpty()&&path.startsWith(dir+"/");}
    static final class Branch extends DefaultMutableTreeNode {
        final Source source;final String path,title;int count;
        Branch(Source s,String p,String text){source=s;path=p;title=text;}
        public String toString(){return title+" ("+count+")";}
    }
    String folderName(String path){return path.isEmpty()?t("Diretório não identificado","Unknown directory"):leaf(path);}
    Branch branch(String dir,Branch project,Map<String,Branch> nodes){
        Branch b=nodes.get(dir);if(b!=null)return b;
        String parent=ReportCollection.parent(dir);
        Branch owner=dir.isEmpty()||dir.equals(project.source.directoryRoot)||parent.isEmpty()||parent.equals(project.source.directoryRoot)||dir.equals(parent)?project:branch(parent,project,nodes);
        b=new Branch(project.source,dir,folderName(dir));nodes.put(dir,b);owner.add(b);return b;
    }
    JPanel build(){
        if(!w.data.sources.contains(source)){
            release();source=w.data.sources.isEmpty()?null:w.data.sources.get(0);folder=null;active=null;entry=null;selected.clear();
        }
        JPanel root=panel(),explorer=panel();center=panel();properties=panel();
        JPanel actions=w.bar();
        actions.add(icon("Adicionar projetos","Add projects","novo-projeto","lucide/book-plus",w::addProjects));
        JButton remove=icon("Remover projeto da coleção","Remove project from collection","excluir","lucide/book-minus",()->{
            if(finishEditor()&&source!=null&&JOptionPane.showConfirmDialog(w.root,t("Remover da coleção? ","Remove from collection? ")+source,source.toString(),JOptionPane.YES_NO_OPTION)==0){
                w.data.sources.remove(source);w.changed();
            }
        });remove.setEnabled(source!=null);actions.add(remove);
        actions.add(icon("Restaurar dados da coleção","Restore collection data","collection-restore","lucide/database-backup",()->{if(finishEditor())w.restore();}));
        actions.add(icon("Conferir células aceitas","Audit accepted cells","revisao-celulas","lucide/list-check",this::audit));
        explorer.add(actions,BorderLayout.NORTH);
        DefaultMutableTreeNode top=new DefaultMutableTreeNode();
        TreePath current=null;
        List<Source> projects=new ArrayList<>(w.data.sources);
        projects.sort((a,b)->Sperm_Morphometry.compareNaturalNames(a.file.getName(),b.file.getName()));
        for(Source s:projects){
            Branch project=new Branch(s,null,s.toString());top.add(project);project.count=s.photos.size();
            Map<String,Branch> nodes=new HashMap<>();
            List<Photo> ordered=new ArrayList<>(s.photos);
            ordered.sort((a,b)->Sperm_Morphometry.compareNaturalNames(a.directory,b.directory));
            for(Photo p:ordered){
                Branch b=branch(p.directory,project,nodes);
                while(b!=project){b.count++;b=(Branch)b.getParent();}
            }
            if(s==source){Branch b=folder==null?project:nodes.get(folder);current=new TreePath((b==null?project:b).getPath());}
        }
        tree=new JTree(top);tree.setRootVisible(false);tree.setShowsRootHandles(true);tree.setBackground(w.theme.token("panel"));tree.setFont(w.theme.font(13,false));
        final Icon projectIcon=new PanelIcon("lucide/file"),folderIcon=new PanelIcon("lucide/folder");
        DefaultTreeCellRenderer renderer=new DefaultTreeCellRenderer(){
            public Component getTreeCellRendererComponent(JTree tr,Object value,boolean sel,boolean exp,boolean terminal,int row,boolean focus){
                super.getTreeCellRendererComponent(tr,value,sel,exp,terminal,row,focus);
                if(value instanceof Branch){Branch b=(Branch)value;setIcon(b.path==null?projectIcon:folderIcon);
                    String suffix=" · "+b.count+(!branchIncluded(b)?" ×":"");String name=b.title;
                    FontMetrics metrics=tr.getFontMetrics(tr.getFont());
                    int available=tr.getVisibleRect().width-24-b.getLevel()*20-metrics.stringWidth(suffix);
                    if(available>12&&metrics.stringWidth(name)>available){
                        int end=name.length();while(end>1&&metrics.stringWidth(name.substring(0,end)+"…")>available)end--;
                        name=name.substring(0,end)+"…";
                    }
                    setText(name+suffix);
                    setToolTipText((b.path==null?b.source.file.toString():b.path)+" · "+b.count);}
                return this;
            }
        };renderer.setBackgroundNonSelectionColor(tree.getBackground());renderer.setTextNonSelectionColor(w.theme.color(2));tree.setCellRenderer(renderer);
        ToolTipManager.sharedInstance().registerComponent(tree);
        if(current!=null){tree.setSelectionPath(current);tree.expandPath(current);tree.scrollPathToVisible(current);}
        tree.addTreeSelectionListener(e->{if(restoringSelection)return;Object obj=tree.getLastSelectedPathComponent();if(!(obj instanceof Branch))return;
            if(!finishEditor()){
                if(e.getOldLeadSelectionPath()!=null)SwingUtilities.invokeLater(()->{
                    if(tree.getLastSelectedPathComponent()!=e.getOldLeadSelectionPath().getLastPathComponent()){
                        restoringSelection=true;try{tree.setSelectionPath(e.getOldLeadSelectionPath());}finally{restoringSelection=false;}
                    }
                });return;
            }
            Branch b=(Branch)obj;source=b.source;folder=b.path;active=null;entry=null;selected.clear();expanded=false;content();});
        explorer.add(new JScrollPane(tree,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER));
        PropertyPane inspector=new PropertyPane();propHeader=w.theme.stack();inspector.add(propHeader,BorderLayout.NORTH);inspector.add(properties);
        JScrollPane vertical=new JScrollPane(inspector,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        vertical.setName("collection-properties-scroll");
        vertical.getViewport().setBackground(w.theme.token("panel"));
        vertical.getViewport().addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){
            if(properties.getComponentCount()>0)properties.getComponent(0).invalidate();
            propHeader.invalidate();inspector.revalidate();
        }});
        right=split(section(t("Visualização","View"),center),section(t("Propriedades","Properties"),vertical),rightRatio,false);
        left=split(section(t("Projetos","Projects"),explorer),right,leftRatio,true);root.add(left);content();
        final JSplitPane horizontal=left,inner=right;final double a=leftRatio,b=rightRatio;
        SwingUtilities.invokeLater(()->{if(horizontal==left&&horizontal.isShowing()){horizontal.getLeftComponent().setVisible(!expanded);inner.getRightComponent().setVisible(!expanded);horizontal.setDividerLocation(expanded?0:a);horizontal.doLayout();if(expanded)inner.setDividerLocation(1.0);else placeDivider(inner,b,false);}});
        return root;
    }
    void placeDivider(JSplitPane pane,double ratio,boolean outer){
        int usable=Math.max(0,pane.getWidth()-pane.getDividerSize());
        int max=usable-Math.min(outer?370:302,Math.max(0,usable-36));
        pane.setDividerLocation(Math.min(max,(int)Math.round(ratio*usable)));
    }
    JSplitPane split(Component first,Component second,double ratio,boolean outer){
        JSplitPane s=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,first,second);
        first.setMinimumSize(new Dimension(36,0));second.setMinimumSize(new Dimension(outer?370:302,0));
        s.setResizeWeight(ratio);s.setContinuousLayout(true);
        s.addComponentListener(new ComponentAdapter(){boolean initialized;
            public void componentResized(ComponentEvent e){
                if(!initialized&&s.getWidth()>60){initialized=true;placeDivider(s,ratio,outer);}
            }});
        s.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY,e->{
            if(s.isShowing()&&s.getWidth()>60&&!expanded){double v=s.getDividerLocation()/(double)(s.getWidth()-s.getDividerSize());
                if(v>.06&&v<.94){if(outer)leftRatio=v;else rightRatio=v;}}
        });return s;
    }
    void content(){
        editing=false;
        if(thumbWorker!=null)thumbWorker.cancel(true);
        if(photoWorker!=null)photoWorker.cancel(true);
        gallery=null;center.removeAll();sequence=new ArrayList<>();
        if(source!=null)for(Photo p:w.data.ordered(source))if(folder==null||folder.equals(p.directory))sequence.add(p);
        if(active==null){loaded=null;original=null;}
        if(source==null){props();center.revalidate();center.repaint();return;}
        if(folder==null)summary();
        else if(active==null){
            center.add(w.theme.label(folderName(folder)+"  ·  "+ReportAppearance.count(sequence.size(), "imagem", "imagens", "image", "images"),13,true),BorderLayout.NORTH);
            center.add(list(false));center.add(w.theme.secondaryLabel(t("Duplo clique para ampliar · Ctrl/Shift para selecionar","Double-click to open · Ctrl/Shift to select"),12,false),BorderLayout.SOUTH);
        }
        else viewer();
        props();center.revalidate();center.repaint();
    }
    void summary(){
        Map<String,int[]> totals=new TreeMap<>((a,b)->{
            int cmp=Sperm_Morphometry.compareNaturalNames(a,b);return cmp==0?a.compareTo(b):cmp;});
        for(Photo p:sequence){
            int[] n=totals.computeIfAbsent(p.directory,key->new int[4]);
            n[0]++;n[1]+=p.accepted.size();if(p.eligible()){n[2]++;n[3]+=p.cells();}
        }
        List<String> paths=new ArrayList<>(totals.keySet());
        javax.swing.table.DefaultTableModel model=w.fixed(t("Pasta","Folder"),t("Imagens","Images"),t("Incluídas","Included"),t("Aceitas","Accepted"),t("Incluídas (cél.)","Included cells"));
        for(String d:paths){int[] n=totals.get(d);String label=d.startsWith(source.directoryRoot+"/")?d.substring(source.directoryRoot.length()+1):folderName(d);
            model.addRow(new Object[]{label,n[0],n[2],n[1],n[3]});}
        JTable rows=w.table(model);rows.getColumnModel().getColumn(0).setPreferredWidth(160);
        rows.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){if(e.getClickCount()==2&&rows.getSelectedRow()>=0){if(!finishEditor())return;folder=paths.get(rows.convertRowIndexToModel(rows.getSelectedRow()));w.refresh();}}});
        center.add(w.theme.label(source+" · "+ReportAppearance.count(paths.size(), "pasta", "pastas", "folder", "folders"),15,true),BorderLayout.NORTH);center.add(w.scrolling(rows));
    }
    static BufferedImage read(Photo p){
        Sperm_Morphometry.Job job=new Sperm_Morphometry.Job(p.name);job.embeddedProject=p.source.file;job.embeddedEntry=ProjetoSapajus.imageKey(p.index);
        String k="job."+p.index+".";job.width=(int)ReportStats.number(p.source.original,k+"width");job.height=(int)ReportStats.number(p.source.original,k+"height");
        ImagePlus image=Sperm_Morphometry.loadJobImage(job);if(image==null)return null;
        try{return image.getBufferedImage();}finally{image.flush();}
    }
    JScrollPane list(boolean strip){
        JList<Photo> rows=new JList<>(sequence.toArray(new Photo[0]));gallery=rows;
        rows.setLayoutOrientation(JList.HORIZONTAL_WRAP);rows.setVisibleRowCount(strip?1:-1);rows.setFixedCellWidth(strip?96:150);rows.setFixedCellHeight(strip?78:119);
        rows.setBackground(w.theme.token("panel"));rows.setForeground(w.theme.color(2));rows.setSelectionMode(strip?ListSelectionModel.SINGLE_SELECTION:ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        rows.setCellRenderer((list,p,i,sel,focus)->{
            JPanel tile=new JPanel(new BorderLayout());Color bg=sel?w.theme.color(1):w.theme.token("panel");tile.setBackground(bg);
            JLabel l=w.theme.label((i+1)+". "+p.name,12,false);l.setOpaque(true);ImageIcon thumb=thumbs.get(p);l.setIcon(thumb);
            l.setBackground(sel?w.theme.color(1):w.theme.token("panel"));l.setBorder(BorderFactory.createEmptyBorder(2,3,2,3));l.setHorizontalAlignment(SwingConstants.CENTER);
            l.setHorizontalTextPosition(SwingConstants.CENTER);l.setVerticalTextPosition(SwingConstants.BOTTOM);tile.add(l);if(!strip){
                JLabel info=w.theme.secondaryLabel((p.eligible()?t("Incluída","Included"):t("Excluída","Excluded"))+" · "+ReportAppearance.count(p.accepted.size(), "célula aceita", "células aceitas", "accepted cell", "accepted cells"),11,false);
                info.setHorizontalAlignment(SwingConstants.CENTER);tile.add(info,BorderLayout.SOUTH);}
            tile.setToolTipText(p.name+" · "+p.directory);return tile;});
        ToolTipManager.sharedInstance().registerComponent(rows);
        if(strip){rows.setSelectedValue(active,true);SwingUtilities.invokeLater(()->rows.ensureIndexIsVisible(sequence.indexOf(active)));}
        else for(Photo p:selected){int i=sequence.indexOf(p);if(i>=0)rows.addSelectionInterval(i,i);}
        rows.addListSelectionListener(e->{if(!e.getValueIsAdjusting()&&gallery==rows){
            if(strip){Photo p=rows.getSelectedValue();if(p!=null&&p!=active)open(p);}
            else{if(restoringSelection)return;if(!finishEditor()){
                    restoringSelection=true;try{rows.clearSelection();for(Photo p:selected){int i=sequence.indexOf(p);if(i>=0)rows.addSelectionInterval(i,i);}}finally{restoringSelection=false;}return;
                }selected.clear();selected.addAll(rows.getSelectedValuesList());entry=null;editing=false;props();}}});
        Runnable choose=()->{Photo p=rows.getSelectedValue();if(p!=null&&!strip)open(p);};
        rows.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){if(e.getClickCount()==2)choose.run();}});
        rows.registerKeyboardAction(e->choose.run(),KeyStroke.getKeyStroke("ENTER"),JComponent.WHEN_FOCUSED);
        JScrollPane scroll=new JScrollPane(rows);if(strip)scroll.setPreferredSize(new Dimension(1,100));
        if(!strip)scroll.getViewport().addComponentListener(new ComponentAdapter(){
            public void componentResized(ComponentEvent e){int width=scroll.getViewport().getExtentSize().width;
                if(width>0)rows.setFixedCellWidth(Math.max(1,width/Math.max(1,width/148)));}
        });
        scroll.getViewport().addChangeListener(e->loadThumbs(rows));SwingUtilities.invokeLater(()->loadThumbs(rows));return scroll;
    }
    void loadThumbs(JList<Photo> rows){
        if(gallery!=rows||!rows.isShowing()||thumbWorker!=null&&!thumbWorker.isDone())return;
        for(int i=rows.getFirstVisibleIndex();i>=0&&i<=rows.getLastVisibleIndex();i++){
            Photo p=rows.getModel().getElementAt(i);if(thumbs.containsKey(p)||failed.contains(p))continue;
            thumbWorker=new SwingWorker<ImageIcon,Void>(){
                protected ImageIcon doInBackground(){
                    BufferedImage src=read(p);if(src==null)return null;
                    double scale=Math.min(140./src.getWidth(),88./src.getHeight());
                    BufferedImage small=new BufferedImage(Math.max(1,(int)(src.getWidth()*scale)),Math.max(1,(int)(src.getHeight()*scale)),BufferedImage.TYPE_INT_RGB);
                    Graphics2D g=small.createGraphics();g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    g.drawImage(src,0,0,small.getWidth(),small.getHeight(),null);g.dispose();return new ImageIcon(small);
                }
                protected void done(){if(isCancelled()||gallery!=rows)return;
                    try{ImageIcon icon=get();if(icon==null)failed.add(p);else thumbs.put(p,icon);}catch(Exception ex){failed.add(p);}
                    rows.repaint();loadThumbs(rows);}
            };thumbWorker.execute();return;
        }
    }
    void open(Photo p){if(!finishEditor()){if(gallery!=null&&active!=null)gallery.setSelectedValue(active,true);return;}folder=p.directory;active=p;entry=null;selected.clear();selected.add(p);zoom=1;content();}
    void viewer(){
        JPanel tools=new JPanel(new GridLayout(1,0,2,0));tools.setOpaque(false);
        tools.add(icon("Galeria","Gallery","lote","lucide/images",()->{if(!finishEditor())return;active=null;entry=null;expanded=false;w.refresh();}));
        int index=sequence.indexOf(active);
        JButton prev=icon("Anterior","Previous","imagem-anterior","lucide/step-back",()->open(sequence.get(index-1)));prev.setEnabled(index>0);tools.add(prev);
        JButton next=icon("Próxima","Next","imagem-posterior","lucide/step-forward",()->open(sequence.get(index+1)));next.setEnabled(index+1<sequence.size());tools.add(next);
        Canvas canvas=new Canvas();JScrollPane scroll=new JScrollPane(canvas);
        tools.add(icon("Ampliar","Zoom in","zoom-mais","lucide/zoom-in",()->canvas.scale(1.5)));
        tools.add(icon("Reduzir","Zoom out","zoom-menos","lucide/zoom-out",()->canvas.scale(1/1.5)));
        tools.add(icon("Enquadrar","Fit","ajustar-tela","lucide/focus",()->{zoom=1;canvas.update();}));
        tools.add(icon("Expandir ou restaurar","Expand or restore","expandir","lucide/maximize-2",()->{expanded=!expanded;
            left.getLeftComponent().setVisible(!expanded);right.getRightComponent().setVisible(!expanded);
            left.setDividerLocation(expanded?0:leftRatio);right.setDividerLocation(expanded?1.0:rightRatio);
            Component film=((BorderLayout)center.getLayout()).getLayoutComponent(BorderLayout.SOUTH);
            if(film!=null)film.setVisible(!expanded);center.revalidate();}));
        tools.add(icon("Selecionar célula","Select cell","cursor","lucide/mouse-pointer",()->{pointer=!pointer;canvas.setCursor(Cursor.getPredefinedCursor(pointer?Cursor.CROSSHAIR_CURSOR:Cursor.DEFAULT_CURSOR));}));
        tools.add(icon("Contornos","Outlines","mostrar-contorno","lucide/eye",()->{outlines=!outlines;canvas.repaint();}));
        tools.add(icon("Identificadores","Identifiers","lista-celulas","lucide/list-ordered",()->{ids=!ids;canvas.repaint();}));
        JPanel heading=panel();
        JLabel name=w.theme.label((index+1)+" / "+sequence.size()+"   "+active.name,13,true);
        name.setToolTipText(active.path);heading.add(name,BorderLayout.NORTH);heading.add(tools);
        center.add(heading,BorderLayout.NORTH);center.add(scroll);JScrollPane film=list(true);film.setVisible(!expanded);center.add(film,BorderLayout.SOUTH);
        scroll.getViewport().addComponentListener(new ComponentAdapter(){public void componentResized(ComponentEvent e){canvas.update();}});
        if(active!=loaded){original=null;Photo target=active;
            photoWorker=new SwingWorker<BufferedImage,Void>(){
                protected BufferedImage doInBackground(){return read(target);}
                protected void done(){if(isCancelled()||active!=target)return;try{original=get();}catch(Exception ex){original=null;}loaded=target;canvas.update();}
            };photoWorker.execute();
        }else canvas.update();
    }
    static Shape shapeOf(Roi roi){
        ShapeRoi shape=roi instanceof ShapeRoi?(ShapeRoi)roi:new ShapeRoi(roi);
        Rectangle origin=shape.getBounds();
        return AffineTransform.getTranslateInstance(origin.x,origin.y).createTransformedShape(shape.getShape());
    }
    final class Canvas extends JComponent{
        double factor(){if(original==null||getParent()==null)return 1;
            Dimension d=((JViewport)getParent()).getExtentSize();
            return Math.max(.001,Math.min(d.width/(double)original.getWidth(),d.height/(double)original.getHeight())*zoom);}
        void scale(double v){zoom=Math.max(.125,Math.min(16,zoom*v));update();}
        void update(){if(original!=null){double f=factor();setPreferredSize(new Dimension((int)Math.ceil(original.getWidth()*f),(int)Math.ceil(original.getHeight()*f)));}revalidate();repaint();}
        double ox(){return (getWidth()-original.getWidth()*factor())/2;}
        double oy(){return (getHeight()-original.getHeight()*factor())/2;}
        Canvas(){addMouseListener(new MouseAdapter(){public void mousePressed(MouseEvent e){
            if(!pointer||original==null||!finishEditor())return;double x=(e.getX()-ox())/factor(),y=(e.getY()-oy())/factor();
            editing=false;entry=null;for(Map.Entry<Integer,Roi> item:active.contours.entrySet())if(shapeOf(item.getValue()).contains(x,y)){entry=item.getKey();break;}
            props();repaint();}});}
        protected void paintComponent(Graphics graphics){
            Graphics2D g=(Graphics2D)graphics.create();try{
                g.setColor(w.theme.token("panel"));g.fillRect(0,0,getWidth(),getHeight());
                if(original==null){g.setColor(w.theme.color(2));g.drawString(active==loaded?t("Imagem indisponível","Image unavailable"):t("Carregando…","Loading…"),10,22);return;}
                double f=factor();g.translate(ox(),oy());g.scale(f,f);g.drawImage(original,0,0,null);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setFont(w.theme.font(12,true).deriveFont((float)(12/f)));
                for(Map.Entry<Integer,Roi> item:active.contours.entrySet()){
                    int j=item.getKey();Roi roi=item.getValue();Rectangle b=roi.getBounds();boolean chosen=Objects.equals(j,entry);
                    g.setColor(chosen?Color.YELLOW:active.eligible()&&!active.excluded.contains(j)?Color.CYAN:Color.LIGHT_GRAY);
                    g.setStroke(new BasicStroke((float)((chosen?3:1.5)/f)));
                    if(outlines||chosen)g.draw(shapeOf(roi));
                    if(ids)g.drawString("#"+active.accepted.get(j),b.x,b.y);
                }
            }finally{g.dispose();}
        }
    }
    List<Photo> scope(){
        if(!selected.isEmpty())return new ArrayList<>(selected);
        List<Photo> photos=new ArrayList<>();
        for(Photo p:source.photos)if(folder==null||under(p.directory,folder))photos.add(p);return photos;
    }
    void line(JPanel box,String text,boolean bold){
        box.add(PropertyPane.line(text,w.theme,bold));box.add(Box.createVerticalStrut(3));
    }
    void props(){
        if(!editing){hasDraft=()->false;commitDraft=()->true;w.status();}
        properties.removeAll();propHeader.removeAll();JPanel box=w.theme.stack();box.setBorder(BorderFactory.createEmptyBorder(6,6,6,6));
        properties.add(box,BorderLayout.NORTH);
        if(source!=null){
            Photo single=selected.size()==1?selected.get(0):null;
            String title=entry!=null?t("Célula #","Cell #")+active.accepted.get(entry):single!=null?single.name:!selected.isEmpty()?ReportAppearance.count(selected.size(), "imagem", "imagens", "image", "images"):folder==null?source.toString():folderName(folder);
            line(propHeader,title,true);
            if(entry==null){
                JPanel row=panel();row.add(w.theme.label(t("Metadados experimentais","Experimental metadata"),13,true));
                JButton editButton=w.compact(editing?"Cancelar":"Editar",editing?"Cancel":"Edit",editing?"lucide/circle-x":"lucide/file-pen-line",()->{editing=!editing;props();});
                editButton.setName("metadata-edit");if(!editing)row.add(editButton,BorderLayout.EAST);w.theme.append(propHeader,row,4);
            }
            List<Photo> scope=scope();boolean any=false,all=true;
            if(entry!=null){any=all=!active.excluded.contains(entry);}
            else if(selected.isEmpty()){any=all=folder==null?source.included:!source.blockedFolders.contains(folder);}
            else for(Photo p:selected){any|=p.included;all&=p.included;}
            JCheckBox include=new JCheckBox(any&&!all?t("Inclusão mista","Mixed inclusion"):t("Incluir na coleção","Include in collection"),all);
            include.setName("context-inclusion");include.setOpaque(false);include.setForeground(w.theme.color(2));include.setFont(w.theme.font(13,true));
            include.addActionListener(e->{boolean value=include.isSelected();if(!finishEditor()){include.setSelected(!value);return;}
                if(entry!=null){if(value)active.excluded.remove(entry);else active.excluded.add(entry);}
                else if(!selected.isEmpty())for(Photo p:selected)w.data.include(p,value);
                else if(folder==null)source.included=value;
                else if(value)source.blockedFolders.remove(folder);else source.blockedFolders.add(folder);
                w.changed();
            });w.theme.append(box,include,4);
            if(entry==null&&(folder!=null||!selected.isEmpty())&&!scope.isEmpty()){
                boolean basalAny=false,basalAll;
                if(selected.isEmpty()){
                    basalAll=Boolean.TRUE.equals(source.baselineFolders.get(folder));basalAny=basalAll;
                }else{
                    basalAll=true;for(Photo p:selected){boolean basal=p.baselineShared();basalAny|=basal;basalAll&=basal;}
                }
                String basalText=basalAny&&!basalAll?t("Condição basal compartilhada · mista","Shared baseline condition · mixed"):
                    t("Condição basal compartilhada","Shared baseline condition");
                JCheckBox basal=new JCheckBox(basalText,basalAll);basal.setName("context-baseline-shared");
                basal.setToolTipText(t("Classifica esta pasta e subpastas, ou as imagens selecionadas, como referência anterior e compartilhada entre tratamentos. O tratamento permanece vazio.",
                    "Marks this folder and subfolders, or selected images, as a pre-treatment reference shared across treatments. Treatment remains empty."));
                basal.setOpaque(false);basal.setForeground(w.theme.color(2));basal.setFont(w.theme.font(13,true));
                basal.addActionListener(e->{boolean value=basal.isSelected();if(!finishEditor()){basal.setSelected(!value);return;}
                    if(!selected.isEmpty())for(Photo p:selected)p.baselineOverride=value;
                    else source.baselineFolders.put(folder,value);
                    w.changed();
                });w.theme.append(box,basal,4);
                line(box,t("A classificação é exclusiva desta coleção e não altera fase, tratamento ou projeto original.",
                    "This collection-only classification does not change stage, treatment, or the original project."),false);
            }
            int eligible=0;for(Photo p:scope)if(p.eligible())eligible++;
            int complete=0;for(Photo p:scope)if(p.eligible())for(int j:p.accepted.keySet()){
                ReportStats.Cell c=p.measured.get(j);if(!p.excluded.contains(j)&&c!=null&&c.complete())complete++;
            }
            int cells=0,includedCells=0;for(Photo p:scope){cells+=p.accepted.size();if(p.eligible())includedCells+=p.cells();}
            if(entry!=null)line(box,active.eligible()&&!active.excluded.contains(entry)?t("Célula incluída","Cell included"):t("Célula excluída","Cell excluded"),false);
            else{
                if(single==null)line(box,eligible+" / "+ReportAppearance.count(scope.size(), "imagem incluída", "imagens incluídas", "included image", "included images"),false);
                else line(box,single.eligible()?t("Imagem incluída","Image included"):t("Imagem excluída","Image excluded"),false);
                line(box,includedCells+" / "+ReportAppearance.count(cells, "célula aceita incluída", "células aceitas incluídas", "included accepted cell", "included accepted cells"),false);
            }
            if(entry==null)line(box,ReportAppearance.measureCounts(includedCells,complete),false);
            if(single!=null)calibration(box,single);
            if(entry!=null){
                line(box,t("Medidas do contorno","Outline measurements"),true);
                ReportStats.Cell cell=active.measured.get(entry);
                String[] params=params();
                for(int i=0;i<4;i++)line(box,params[i]+"   "+(cell!=null&&ReportStats.valid(cell.values[i])?String.format(locale(),"%.4f",cell.values[i]):"—"),false);
                if(active.issues.containsKey(entry))line(box,active.issues.get(entry),false);
                line(box,source.toString(),false);line(box,active.name,false);
                for(int i:new int[]{ReportCollection.TREATMENT,ReportCollection.PHASE})
                    line(box,w.fields()[i]+": "+(active.value(i).isEmpty()?t("Não informado","Unspecified"):active.value(i))
                        +" ("+active.origin(i)+")",false);
                String historicalPhase=active.proposalPhase(entry);
                if(!historicalPhase.isEmpty())line(box,t("Fase registrada na proposta: ","Stage recorded at proposal: ")+historicalPhase,false);
            }else{
                if(editing)editor(box,scope);
                else for(int i:new int[]{1,6,5,2,3,4,0,7,8,9}){
                    if(i==0)line(box,t("Características do projeto","Project characteristics"),true);
                    String value=null;boolean mixed=false;
                    for(Photo p:scope){String v=p.value(i);if(value==null)value=v;else if(!value.equals(v)){mixed=true;break;}}
                    String origin="";
                    if(single!=null&&ReportCollection.importedField(i))origin=single.origin(i);
                    else if(single!=null){String inherited=single.inheritedFolder(i);
                        origin=single.overrides[i]!=null?t("imagem","image"):inherited!=null?folderName(inherited):t("projeto","project");}
                    String shown=mixed?t("Valores mistos","Mixed values"):value==null||value.isEmpty()?t("Não informado","Unspecified"):CatalogLabels.display(i,value,UiText.english);
                    line(box,w.fields()[i]+"   "+shown+(origin.isEmpty()?"":" ("+origin+")"),false);
                    if(single!=null&&ReportCollection.importedField(i)&&!single.origin(i).equals(single.importedOrigin(i)))
                        line(box,t("Origem disponível: ","Source value available: ")+
                            (single.imported[i]==null||single.imported[i].isEmpty()?single.importedOrigin(i):
                            (i==ReportCollection.PHASE?phaseLabel(single.imported[i]):single.imported[i])+" ("+single.importedOrigin(i)+")"),false);
                    if(single==null&&source.legacyBlank.contains(i))
                        line(box,t("Valor vazio preservado da coleção antiga. Use Editar para reconciliar com o projeto de origem.",
                            "Blank retained from legacy collection. Use Edit to reconcile with the source project."),false);
                }

                w.theme.append(box,w.button(t("Ordem das fases","Stage order"),w::phaseOrder),2);
            }
        }
        propHeader.revalidate();propHeader.repaint();properties.revalidate();properties.repaint();
    }
    Locale locale(){return UiText.english?Locale.US:new Locale("pt","BR");}
    String[] params(){return new String[]{t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};}
    void calibration(JPanel box,Photo p){
        line(box,t("Calibração","Calibration"),true);
        if(Double.isFinite(p.scale))line(box,String.format(locale(),"%.6f µm/px",p.scale)+" · "+(p.calibration==null?p.origin.label(UiText.english):p.calibration.detail()),false);
        else {
            line(box,p.origin==ReportCalibration.CONFLICT?t("Requer conferência","Review required"):t("Sem calibração","No calibration"),false);
            String k="job."+p.index+".";
            if(p.origin==ReportCalibration.CONFLICT)for(String field:new String[]{"shared",k+"confirmed",k+"pixelWidth",k+"pixelHeight",k+"unit"})
                line(box,field.replace(k,"")+" = "+source.original.getProperty(field,"—"),false);
        }
    }
    void editor(JPanel box,List<Photo> scope){
        JCheckBox recursive=new JCheckBox(t("Incluir subpastas","Include subfolders"),true);
        recursive.setOpaque(false);recursive.setForeground(w.theme.color(2));
        boolean atFolder=selected.isEmpty()&&folder!=null;
        if(atFolder)w.theme.append(box,recursive,2);
        Map<Integer,JComboBox<String>> inputs=new LinkedHashMap<>();
        Map<Integer,String> before=new LinkedHashMap<>();
        for(int i:new int[]{1,6,5,2,3,4}){
            String inherited=null;boolean mixed=false;
            for(Photo p:scope){String val=p.value(i);if(inherited==null)inherited=val;else if(!inherited.equals(val)){mixed=true;break;}}
            String shown=mixed?t("Valores mistos","Mixed values"):inherited==null||inherited.isEmpty()?"—":inherited;
            line(box,w.fields()[i]+"   ·   "+shown,true);
            JComboBox<String> input=new JComboBox<>();input.setEditable(true);input.setName("metadata-"+ReportCollection.fields[i]);
            LinkedHashSet<String> choices=new LinkedHashSet<>();
            if(i==4)Collections.addAll(choices,UiText.english?phaseEN:phasePT);
            if(i!=5)for(Photo p:w.data.photos())if(!p.value(i).isEmpty())choices.add(p.value(i));
            for(String item:choices)input.addItem(item);
            input.setMaximumRowCount(10);inputs.put(i,input);
            if(i==5){
                JPanel row=panel();row.add(input);
                row.add(w.button(t("Calendário","Calendar"),()->CollectionCalendar.pick(input,locale())),BorderLayout.EAST);
                w.theme.append(box,row,1);
            }else w.theme.append(box,input,1);
        }
        Runnable populate=()->{
            for(Map.Entry<Integer,JComboBox<String>> field:inputs.entrySet()){
                int i=field.getKey();String value=null;
                if(selected.isEmpty()){
                    String[] own=atFolder?(recursive.isSelected()?source.recursive:source.direct).get(folder):source.defaults;
                    if(own!=null)value=own[i];
                }else{
                    value=selected.get(0).overrides[i];for(Photo p:selected)if(!Objects.equals(value,p.overrides[i])){value=null;break;}
                }
                before.put(i,value==null?"":i==4?phaseLabel(value):value);field.getValue().getEditor().setItem(before.get(i));
            }
        };populate.run();recursive.addActionListener(e->{
            if(hasDraft.getAsBoolean()){recursive.setSelected(!recursive.isSelected());return;}populate.run();
        });
        JCheckBox clear=new JCheckBox(t("Limpar campo selecionado","Clear selected field"));
        JComboBox<String> clearField=new JComboBox<>();for(Integer i:inputs.keySet())clearField.addItem(w.fields()[i]);
        clear.setOpaque(false);clear.setFont(w.theme.font(13,false));clear.setForeground(w.theme.color(2));
        clear.setName("metadata-clear");clearField.setName("metadata-clear-field");clearField.setEnabled(false);
        String effect=t("Escolha entre herdar o valor de origem ou manter a ausência explícita.",
            "Choose whether to inherit the source value or keep an explicit blank.");
        clear.setToolTipText(effect);clearField.setToolTipText(effect);
        clearField.getAccessibleContext().setAccessibleName(t("Campo a limpar","Field to clear"));
        JComboBox<String> clearing=new JComboBox<>(new String[]{
            t("Remover edição e herdar","Remove edit and inherit"),t("Deixar explicitamente vazio","Set explicitly blank")});
        clearing.setName("metadata-clear-mode");clearing.setEnabled(false);
        clear.addItemListener(e->{clearField.setEnabled(clear.isSelected());clearing.setEnabled(clear.isSelected());});
        JPanel clearRow=panel();clearRow.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1,0,0,0,w.theme.token("border")),BorderFactory.createEmptyBorder(4,0,0,0)));clearRow.add(clear);clearRow.add(clearField,BorderLayout.CENTER);clearRow.add(clearing,BorderLayout.SOUTH);w.theme.append(box,clearRow,2);
        hasDraft=()->{
            if(clear.isSelected())return true;
            for(Map.Entry<Integer,JComboBox<String>> field:inputs.entrySet())
                if(!Objects.equals(before.get(field.getKey()),field.getValue().getEditor().getItem()))return true;
            return false;
        };
        commitDraft=()->{
            Map<Integer,String> changes=new LinkedHashMap<>();
            for(Map.Entry<Integer,JComboBox<String>> field:inputs.entrySet()){
                String v=Objects.toString(field.getValue().getEditor().getItem(),"");
                if(!v.equals(before.get(field.getKey())))changes.put(field.getKey(),v);
            }
            int clearIndex=clear.isSelected()?new ArrayList<>(inputs.keySet()).get(clearField.getSelectedIndex()):-1;
            if(clearIndex>=0)changes.put(clearIndex,"");
            if(changes.isEmpty())return true;
            if(changes.containsKey(5)&&!changes.get(5).isEmpty()&&!CollectionCalendar.valid(changes.get(5),locale())){
                JOptionPane.showMessageDialog(w.root,t("Use uma data válida em DD/MM/AAAA.","Use a valid date in DD/MM/YYYY."));return false;
            }
            if(changes.containsKey(4)){
                String[] labels=UiText.english?phaseEN:phasePT;
                int preset=inputs.get(4).getSelectedIndex();
                if(preset>=0&&preset<labels.length&&labels[preset].equals(changes.get(4)))
                    changes.put(4,phasePrefix+phaseIDs[preset]);
            }
            Map<String,String[]> rules=recursive.isSelected()?source.recursive:source.direct;
            String[] own=atFolder?rules.get(folder):source.defaults;
            boolean replace=false;
            for(int i:changes.keySet()){
                if(selected.isEmpty())replace|=differs(own==null?null:own[i],changes.get(i));
                else for(Photo p:selected)replace|=differs(p.overrides[i],changes.get(i));
            }
            if(replace&&JOptionPane.showConfirmDialog(w.root,t("Substituir os valores definidos neste nível?","Replace values set at this level?"),t("Metadados","Metadata"),JOptionPane.YES_NO_OPTION)!=0)return false;
            if(atFolder&&own==null){own=new String[w.fields().length];rules.put(folder,own);}
            for(int i:changes.keySet()){
                String v=changes.get(i);
                boolean inherited=v.isEmpty()&&(i!=clearIndex||clearing.getSelectedIndex()==0);
                String edited=inherited&&(ReportCollection.importedField(i)||atFolder||!selected.isEmpty())?null:v;
                if(selected.isEmpty()){
                    own[i]=edited;
                    if(!atFolder)source.legacyBlank.remove(i);
                }else for(Photo p:selected)p.overrides[i]=edited;
                if(i==4&&!v.startsWith(phasePrefix)&&!v.isEmpty()&&!w.data.phases.contains(v))w.data.phases.add(v);
            }
            w.analysis.invalidate();w.dirty=true;return true;
        };
        JButton apply=w.button(t("Aplicar","Apply"),()->{if(commitDraft.getAsBoolean()){editing=false;w.refresh();}});
        apply.setName("metadata-apply");JPanel buttons=w.bar();buttons.add(apply);
        JButton cancel=w.button(t("Cancelar","Cancel"),()->{editing=false;props();w.status();});
        cancel.setName("metadata-edit");buttons.add(cancel);w.theme.append(propHeader,buttons,1);
        javax.swing.event.DocumentListener changed=new javax.swing.event.DocumentListener(){
            public void insertUpdate(javax.swing.event.DocumentEvent e){w.status();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){w.status();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){w.status();}
        };
        for(JComboBox<String> field:inputs.values())
            ((JTextField)field.getEditor().getEditorComponent()).getDocument().addDocumentListener(changed);
        clear.addItemListener(e->w.status());
    }
    static boolean differs(String previous,String value){return previous!=null&&!previous.isEmpty()&&!previous.equals(value);}
    void audit(){
        List<Photo> photos=new ArrayList<>();List<Integer> entries=new ArrayList<>();
        javax.swing.table.DefaultTableModel model=w.fixed(t("Projeto","Project"),t("Pasta","Folder"),t("Imagem","Image"),"ID","ROI",t("Parâmetros indisponíveis","Unavailable parameters"),t("Motivo","Reason"));
        for(Photo p:w.data.photos())for(int j:p.accepted.keySet()){
            String reason=p.issues.get(j);
            if(!p.eligible()||p.excluded.contains(j)){
                String excluded=t("Excluída na coleção","Excluded in collection");
                reason=reason==null?excluded:excluded+" · "+reason;
            }
            if(reason==null)continue;
            List<String> missing=new ArrayList<>();ReportStats.Cell c=p.measured.get(j);
            for(int i=0;i<4;i++)if(c==null||!ReportStats.valid(c.values[i]))missing.add(params()[i]);
            model.addRow(new Object[]{p.source,p.directory,p.name,p.accepted.get(j),ProjetoSapajus.roiKey(p.index,j),String.join(", ",missing),reason});
            photos.add(p);entries.add(j);
        }
        if(photos.isEmpty()){JOptionPane.showMessageDialog(w.root,t("Todas as células aceitas e incluídas têm as quatro medidas válidas.","All included accepted cells have four valid measurements."));return;}
        JTable table=w.table(model);table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);int[] widths={120,230,180,50,165,310,400};
        for(int i=0;i<widths.length;i++)table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        table.setRowSelectionInterval(0,0);JScrollPane scroll=w.scrolling(table);scroll.setPreferredSize(new Dimension(760,220));
        if(JOptionPane.showOptionDialog(w.root,scroll,t("Conferência das medidas","Measurement audit"),JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,new Object[]{t("Localizar célula","Locate cell"),t("Fechar","Close")},null)==0&&table.getSelectedRow()>=0){
            int i=table.convertRowIndexToModel(table.getSelectedRow());Photo p=photos.get(i);source=p.source;folder=p.directory;active=p;entry=entries.get(i);selected.clear();selected.add(p);zoom=1;w.refresh();
        }
    }
}
