package spermtracej.v088test;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

final class TrendsPanel {
    final ReportView view;
    final AnalysisPlan plan;
    final ContourTrends trends;
    final JPanel root=new JPanel(new BorderLayout()), tiles=new JPanel(new GridBagLayout());
    boolean occupancy,complete;
    TrendsPanel(ReportView view){
        this.view=view;plan=view.w.analysis.published;trends=new ContourTrends(plan);
    }
    String t(String pt,String en){return view.t(pt,en);}
    JPanel panel(){
        root.setBackground(view.w.theme.token("panel"));tiles.setOpaque(false);
        JLabel status=view.label(t("Alinhando contornos…","Aligning outlines…"),false);root.add(status,BorderLayout.NORTH);
        new SwingWorker<Void,Void>(){
            protected Void doInBackground(){trends.compute();return null;}
            protected void done(){
                if(view.w.analysis.published!=plan)return;
                try{get();root.removeAll();build();complete=true;root.revalidate();root.repaint();}
                catch(Exception error){status.setText(t("Falha ao preparar contornos. Gere novamente o relatório.","Could not prepare outlines. Generate the report again."));}
            }
        }.execute();return root;
    }
    void build(){
        JPanel toolbar=view.w.bar();
        JComboBox<String> mode=new JComboBox<>(new String[]{t("Sobreposição de contornos","Outline overlay"),t("Ocupação espacial","Spatial occupancy")});
        mode.setName("trend-display");toolbar.add(mode);
        JLabel legend=view.label("",false);toolbar.add(legend);
        Runnable change=()->{occupancy=mode.getSelectedIndex()==1;
            legend.setText(occupancy?t("Branco 0% · preto 100% · peso igual por unidade","White 0% · black 100% · equal weight per unit"):
                t("Cada linha representa uma célula · eixo sem polaridade","Each line represents one cell · axis without polarity"));
            tiles.repaint();};
        change.run();mode.addActionListener(e->change.run());root.add(toolbar,BorderLayout.NORTH);
        List<String> rows=new ArrayList<>(),cols=new ArrayList<>();
        if(plan.config.factors.size()==2){
            for(List<String> key:trends.groups.keySet()){
                if(!rows.contains(key.get(0)))rows.add(key.get(0));
                if(!cols.contains(key.get(1)))cols.add(key.get(1));
            }
            if(plan.config.factors.get(1)==4)cols.sort(Comparator.comparingInt(k->plan.phaseRanks.getOrDefault(k,Integer.MAX_VALUE)));
        }
        boolean matrix=!cols.isEmpty()&&cols.size()<=24&&(long)cols.size()*rows.size()<=Math.max(64,4L*trends.groups.size());
        if(matrix){
            for(int i=0;i<rows.size();i++)place(view.label(AnalysisPlan.label(plan.config.factors.get(0),rows.get(i)),true),0,i+1);
            for(int i=0;i<cols.size();i++)place(view.label(AnalysisPlan.label(plan.config.factors.get(1),cols.get(i)),true),i+1,0);
        }
        int index=0;
        for(Map.Entry<List<String>,ContourTrends.Group> item:trends.groups.entrySet()){
            List<String> key=item.getKey();ContourTrends.Group group=item.getValue();
            JPanel tile=new JPanel(new BorderLayout());tile.setOpaque(false);
            if(!matrix)tile.add(view.label(view.group(key),true),BorderLayout.NORTH);
            tile.add(new Plot(group));
            JButton count=view.w.button(group.used+"/"+group.observations.size()+(group.observations.size()==1?t(" contorno"," outline"):t(" contornos"," outlines"))+" · "+ReportAppearance.units(plan.config.unit,group.units.size(),UiText.english),()->records(key,group));
            count.setToolTipText(t("Conferir registros do grupo","Review group records"));tile.add(count,BorderLayout.SOUTH);
            place(tile,matrix?1+cols.indexOf(key.get(1)):index%3,matrix?1+rows.indexOf(key.get(0)):index/3);index++;
        }
        JPanel holder=new JPanel(new BorderLayout());holder.setOpaque(false);holder.add(tiles,BorderLayout.NORTH);
        JScrollPane scroll=new JScrollPane(holder);
        scroll.getViewport().setBackground(view.w.theme.token("panel"));
        root.add(scroll);
    }
    void place(Component c,int x,int y){
        GridBagConstraints pos=new GridBagConstraints();pos.gridx=x;pos.gridy=y;pos.insets=new Insets(3,5,3,5);tiles.add(c,pos);
    }
    final class Plot extends JComponent {
        final ContourTrends.Group group;
        Plot(ContourTrends.Group g){group=g;setPreferredSize(new Dimension(ContourTrends.SIZE,ContourTrends.SIZE+21));}
        protected void paintComponent(Graphics g){
            int n=ContourTrends.SIZE;g.setColor(Color.WHITE);g.fillRect(0,0,getWidth(),getHeight());
            g.setColor(Color.BLACK);
            if(group.used==0){g.drawString(t("Sem contorno elegível","No eligible outlines"),6,n/2);return;}
            g.drawImage(occupancy?group.occupancy:group.overlay,0,0,null);
            double base=Math.pow(10,Math.floor(Math.log10(trends.span/3))),ratio=trends.span/(3*base);
            double bar=base*(ratio>=5?5:ratio>=2?2:1);
            int length=(int)Math.round(n*bar/trends.span);
            g.drawLine(6,n+10,6+length,n+10);g.drawString(ReportAppearance.scale(bar,UiText.english),11+length,n+15);
        }
    }
    void records(List<String> key,ContourTrends.Group group){
        DefaultTableModel model=view.w.fixed(t("Projeto","Project"),t("Imagem","Image"),"ID",t("Entrada (base 0)","Entry (zero based)"),t("Estado","Status"));
        for(ContourTrends.Observation o:group.observations)
            model.addRow(new Object[]{o.photo.source,o.photo.name,o.photo.accepted.get(o.entry),o.entry,o.issue==null?t("Utilizado","Used"):o.issue});
        JTable table=view.w.table(model);
        String locate=t("Localizar na Coleção","Locate in Collection");
        int choice=JOptionPane.showOptionDialog(root,new JScrollPane(table),view.group(key),JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,new Object[]{locate,t("Fechar","Close")},null);
        if(choice==0&&table.getSelectedRow()>=0&&view.w.analysis.published==plan){
            ContourTrends.Observation o=group.observations.get(table.convertRowIndexToModel(table.getSelectedRow()));
            view.w.analysis.locate(new AnalysisPlan.Issue(o.photo,o.entry,"",false));
        }
    }
}
