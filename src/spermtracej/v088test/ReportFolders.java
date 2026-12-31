package spermtracej.v088test;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.tree.*;

/** Tree selections and table rows address the same Photo objects. */
final class ReportFolders {
    boolean grouped=true;
    int divider=230;
    final Set<ReportCollection.Photo> picked=new LinkedHashSet<>();
    static class Node extends DefaultMutableTreeNode {
        final ReportCollection.Source source;final String folder;
        Node(Object display,ReportCollection.Source s,String f){super(display);source=s;folder=f;}
    }
    static Node folder(Map<String,Node> nodes,Node project,String path,ReportsWindow w){
        Node known=nodes.get(path);if(known!=null)return known;
        String parent=ReportCollection.parent(path);
        Node owner=parent.isEmpty()?project:folder(nodes,project,parent,w);
        String name=path.isEmpty()?w.t("Diretório não identificado","Unknown directory"):path.substring(path.lastIndexOf('/')+1);
        Node child=new Node(name.isEmpty()?"/":name,project.source,path);
        owner.add(child);nodes.put(path,child);return child;
    }
    Component view(ReportsWindow w,List<ReportCollection.Photo> list,JTable table,boolean metadata){
        JPanel panel=new JPanel(new BorderLayout());panel.setBackground(w.theme.token("panel"));JPanel bar=w.bar();
        JComboBox<String> mode=new JComboBox<>(new String[]{w.t("Por pasta","By folder"),w.t("Lista completa","Full list")});
        mode.setSelectedIndex(grouped?0:1);bar.add(mode);
        Node root=new Node("",null,null);Map<ReportCollection.Source,Node> projects=new LinkedHashMap<>();
        Map<ReportCollection.Source,Map<String,Node>> folders=new HashMap<>();
        for(ReportCollection.Photo p:list){
            Node project=projects.computeIfAbsent(p.source,s->{Node n=new Node(s,s,null);root.add(n);return n;});
            Node dir=folder(folders.computeIfAbsent(p.source,s->new HashMap<>()),project,p.directory,w);
            dir.add(new Node(p.name,p.source,null){ public Object getUserObject(){return p;} public String toString(){return p.name;} });
        }
        boolean[] expanding={false};
        JTree tree=new JTree(root){
            @Override protected void setExpandedState(TreePath path,boolean state){
                boolean previous=expanding[0];expanding[0]=true;
                try{super.setExpandedState(path,state);}finally{expanding[0]=previous;}
            }
        };tree.setRootVisible(false);tree.setShowsRootHandles(true);
        tree.setFont(w.theme.font(13,false));tree.setBackground(w.theme.token("panel"));
        DefaultTreeCellRenderer renderer=(DefaultTreeCellRenderer)tree.getCellRenderer();
        renderer.setBackgroundNonSelectionColor(tree.getBackground());renderer.setTextNonSelectionColor(w.theme.color(2));
        for(Node project:projects.values()){
            Node branch=project;tree.expandPath(new TreePath(branch.getPath()));
            while(branch.getChildCount()==1){
                Node child=(Node)branch.getChildAt(0);if(child.folder==null)break;
                tree.expandPath(new TreePath(child.getPath()));branch=child;
            }
        }
        if(grouped){
            bar.add(w.button(w.t("Expandir tudo","Expand all"),()->{for(int i=0;i<tree.getRowCount();i++)tree.expandRow(i);}));
            bar.add(w.button(w.t("Recolher tudo","Collapse all"),()->{for(int i=tree.getRowCount()-1;i>=0;i--)tree.collapseRow(i);}));
            if(metadata)bar.add(w.button(w.t("Padrão da pasta","Folder default"),()->edit(w,tree)));
            JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,new JScrollPane(tree),w.scrolling(table));split.setDividerLocation(divider);split.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY,e->divider=split.getDividerLocation());panel.add(split);
        }else panel.add(w.scrolling(table));
        panel.add(bar,BorderLayout.NORTH);
        for(int r=0;r<list.size();r++)if(picked.contains(list.get(r)))table.addRowSelectionInterval(r,r);
        table.getSelectionModel().addListSelectionListener(e->{if(!e.getValueIsAdjusting()){
            picked.removeAll(list);picked.addAll(w.selected(table,list));
        }});
        tree.addTreeSelectionListener(e->{if(expanding[0])return;TreePath[] paths=tree.getSelectionPaths();if(paths==null)return;
            Set<Object> chosen=new HashSet<>();for(TreePath path:paths){
                Node n=(Node)path.getLastPathComponent();Enumeration<?> descendants=n.depthFirstEnumeration();
                while(descendants.hasMoreElements())chosen.add(((Node)descendants.nextElement()).getUserObject());
            }
            table.getSelectionModel().setValueIsAdjusting(true);table.clearSelection();
            for(int i=0;i<list.size();i++)if(chosen.contains(list.get(i))){int v=table.convertRowIndexToView(i);if(v>=0)table.addRowSelectionInterval(v,v);}
            table.getSelectionModel().setValueIsAdjusting(false);
        });
        mode.addActionListener(e->{grouped=mode.getSelectedIndex()==0;w.refresh();});
        return panel;
    }
    void edit(ReportsWindow w,JTree tree){
        List<Node> dirs=new ArrayList<>();TreePath[] paths=tree.getSelectionPaths();
        if(paths!=null)for(TreePath p:paths){Node n=(Node)p.getLastPathComponent();if(n.folder!=null&&!n.folder.isEmpty())dirs.add(n);}
        if(dirs.isEmpty()){JOptionPane.showMessageDialog(w.root,w.t("Selecione uma ou mais pastas na árvore.","Select one or more folders in the tree."));return;}
        JComboBox<String> field=new JComboBox<>(w.fields());JTextField value=new JTextField(24);
        JCheckBox descendants=new JCheckBox(w.t("Incluir subpastas","Include subfolders"),true);
        Object[] form={field,value,descendants,w.t("Limpe o valor para remover este padrão.","Clear the value to remove this default.")};
        if(JOptionPane.showConfirmDialog(w.root,form,w.t("Padrão da pasta","Folder default"),JOptionPane.OK_CANCEL_OPTION)!=0)return;
        for(Node n:dirs){Map<String,String[]> rules=descendants.isSelected()?n.source.recursive:n.source.direct;
            String v=value.getText().trim();rules.computeIfAbsent(n.folder,k->new String[ReportCollection.fields.length])[field.getSelectedIndex()]=v.isEmpty()?null:v;
            if(descendants.isSelected()&&n.source.direct.containsKey(n.folder))n.source.direct.get(n.folder)[field.getSelectedIndex()]=null;
        }
        w.changed();
    }
}
