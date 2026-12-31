package spermtracej.v088test;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import static spermtracej.v088test.PortableProjects.t;
import spermtracej.v088test.ReferenceStore.Revision;

/** Same read-only statistics in the library, setup and import preview. */
final class ScientificReference extends JPanel {
    final JLabel summary=new JLabel(" ");
    final DefaultTableModel rows=new DefaultTableModel(new Object[]{t("Medida","Measure"),t("Unidade","Unit"),t("Média","Mean"),t("Desvio","SD"),t("Mínimo","Min"),t("Máximo","Max"),"n"},0){
        public boolean isCellEditable(int r,int c){return false;}
    };
    final JTable table=new JTable(rows);
    ScientificReference(){
        super(new BorderLayout(0,3));setOpaque(false);
        add(summary,BorderLayout.NORTH);
        table.setRowHeight(22);table.getTableHeader().setReorderingAllowed(false);
        table.setPreferredScrollableViewportSize(new Dimension(785,88));
        table.getColumnModel().getColumn(0).setPreferredWidth(125);
        JScrollPane grid=new JScrollPane(table);grid.setColumnHeaderView(table.getTableHeader());add(grid);display(null);
    }
    static String label(Revision r){
        if(r==null)return t("Sem referência • preenchimento manual","No reference • manual entry");
        Properties p=r.data;
        String source=ProfileTrail.source(p);
        return p.getProperty("species","—")+" · "+CatalogLabels.display(7,p.getProperty("stain","—"),UiText.english)+" · "+
            p.getProperty("phase","—")+" · "+p.getProperty("name","—")+" · v"+r.version+" · "+r.id.toString().substring(0,8)+" · "+
            (source.isEmpty()?t("Fonte não informada","Source not reported"):source);
    }
    void display(Revision r){
        rows.setRowCount(0);
        String absent=t("Não informado","Not reported");
        String[] labels={t("Área","Area"),t("Perímetro","Perimeter"),t("Comprimento","Length"),t("Largura","Width")};
        if(r!=null)for(int i=0;i<4;i++){
            String k=ReferenceStore.measures[i];
            Object[] row=new Object[7];row[0]=labels[i];row[1]=r.data.getProperty(k+".unit",i==0?"µm²":"µm");
            for(int j=0;j<5;j++)row[j+2]=r.data.getProperty(k+"."+ReferenceStore.stats[j],absent);
            rows.addRow(row);
        }
        String msg=r==null?t("Selecione uma referência para consultar as medidas.","Select a reference to view measurements."):
            t("Método • ","Method • ")+r.data.getProperty("measurement",absent)+"    "+t("Fonte • ","Source • ")+(ProfileTrail.source(r.data).isEmpty()?absent:ProfileTrail.source(r.data));
        summary.setText(msg);summary.setToolTipText(msg);
    }
    static DefaultListCellRenderer renderer(){
        return new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> l,Object v,int i,boolean on,boolean focus){
                String s=label((Revision)v);
                super.getListCellRendererComponent(l,s,i,on,focus);setToolTipText(s);return this;
            }
        };
    }
}
