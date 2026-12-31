package spermtracej.v088test;

import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import static spermtracej.v088test.PortableProjects.t;
import spermtracej.v088test.SpeciesSettings.ProfileManager;
import spermtracej.v088test.DetectionProfiles.Profile;
import spermtracej.v088test.ReferenceStore.Revision;

/** The selection table is a draft. No writing on opening, selecting or canceling. */
final class TransferPanel {
    static JScrollPane text(String msg,int rows){
        JTextArea area=new JTextArea(msg,rows,58);area.setEditable(false);area.setCaretPosition(0);
        area.setLineWrap(true);area.setWrapStyleWord(true);return new JScrollPane(area);
    }
    static String describe(Properties p){
        StringBuilder b=new StringBuilder();
        for(String k:new TreeSet<>(p.stringPropertyNames()))
            if(!p.getProperty(k).isEmpty())b.append(k+"  =  "+p.getProperty(k)+"\n");
        return b.toString();
    }
    static void details(Component owner,Revision r){
        ScientificReference card=new ScientificReference();card.display(r);
        JPanel box=new JPanel(new BorderLayout());box.add(new JLabel(ScientificReference.label(r)),BorderLayout.NORTH);
        box.add(card);JToggleButton technical=new JToggleButton(t("Detalhes técnicos","Technical details"));
        JPanel extra=new JPanel(new BorderLayout());extra.add(technical,BorderLayout.NORTH);
        JScrollPane info=text(describe(r.data),8);info.setVisible(false);extra.add(info);box.add(extra,BorderLayout.SOUTH);
        technical.addActionListener(e->{info.setVisible(technical.isSelected());SwingUtilities.getWindowAncestor(box).pack();});
        JOptionPane.showMessageDialog(owner,box,t("Revisão · leitura","Revision · read only"),JOptionPane.PLAIN_MESSAGE);
    }
    static void history(ProfileManager m){
        try{
            DetectionProfiles repo=m.repo();repo.trail.verify(repo);
            Map<String,Properties> rows=new LinkedHashMap<>();
            for(Properties e:repo.trail.events.values()){
                String id=e.getProperty("event");
                String type="profile".equals(e.getProperty("link.scope"))?t("Referência associada","Linked reference"):
                    "import".equals(e.getProperty("action"))?t("Importação","Import"):
                    "review".equals(e.getProperty("action"))?t("Consulta","Review"):t("Revogação","Revocation");
                Profile destination=repo.find(e.getProperty("after"));
                rows.put(e.getProperty("utc")+" · "+type+" · "+(destination==null?"":destination.name+" v"+destination.version)+" · "+
                    (e.containsKey("field")?ParameterLabels.label(e.getProperty("field")):"")+" · "+
                    e.getProperty("reference")+" · "+id.substring(0,8)+(repo.trail.revoked(id)?t(" · Revogada"," · Revoked"):""),e);
            }
            if(rows.isEmpty()){ProfileTheme.choose(m.dialog,t("Sem eventos.","No events."),t("Histórico","History"),m.panel,t("Fechar","Close"));return;}
            JComboBox<Object> list=new JComboBox<>(rows.keySet().toArray());
            if(ProfileTheme.confirm(m.dialog,list,t("Histórico","History"),m.panel)!=0)return;
            Object key=list.getSelectedItem();
            if(key==null)return;
            Properties e=rows.get(key);String id=e.getProperty("event");
            if("review".equals(e.getProperty("action"))&&!repo.trail.revoked(id)){
                if(ProfileTheme.choose(m.dialog,text(describe(e),16),t("Associação para consulta • limites preservados","Reference link • limits unchanged"),m.panel,
                    t("Fechar","Close"),t("Revogar consulta ou associação","Revoke review or link"))==1)repo.revoke(id);
            }else ProfileTheme.choose(m.dialog,text(describe(e),16),t("Histórico","History"),m.panel,t("Fechar","Close"));
        }catch(Exception e){ProfileTheme.choose(m.dialog,e.getMessage(),t("Histórico","History"),m.panel,t("Fechar","Close"));}
    }
    static boolean eligibleSource(Revision r,Profile p){
        return !ProfileTrail.unknownStain(r.data.getProperty("stain"))&&
            SpeciesSettings.sameTaxon(r.data.getProperty("species"),p.species);
    }
    static DefaultTableModel model(DetectionProfiles repo,Profile draft,Revision r){
        DefaultTableModel model=new DefaultTableModel(new Object[]{t("Usar","Use"),t("Origem","Source"),t("Original","Original"),t("Destino","Target"),
            t("Próprio","Own"),t("Efetivo","Effective"),t("De","From"),t("Proposto","Proposed"),t("Unidade","Unit"),t("Restrição","Restriction")},0){
            public Class<?> getColumnClass(int col){return col==0?Boolean.class:Object.class;}
            public boolean isCellEditable(int row,int col){return (col==0||col==7)&&"".equals(getValueAt(row,9));}
        };
        for(String k:DetectionProfiles.DIMENSIONS){
            String src=ProfileTrail.refKey(k),original=r.data.getProperty(src,"");
            model.addRow(new Object[]{false,src,original,k,draft.values.get(k),repo.effective(draft).v.get(k),repo.origin(draft,k),original,ProfileTrail.unit(k),ProfileTrail.reason(r,k)});
        }
        return model;
    }
    static void open(ProfileManager m,DetectionProfiles repo,Profile p,boolean importing)throws Exception{
        ReferenceStore store=new ReferenceStore();store.current();
        String title=importing?t("Importar valores selecionados","Import selected values"):t("Associação para consulta • limites preservados","Reference link • limits unchanged");
        Revision r=m.reference();
        if(r==null||!eligibleSource(r,p)||m.ambiguous(r))throw new IllegalArgumentException(t("Confira a referência e identifique a coloração de origem.","Check the reference and identify its source stain."));
        store.requireCurrent(r);
        String stain=r.data.getProperty("stain","");
        boolean cross=!p.stain.equals(ProfileTrail.stain(stain));
        JTextField why=new JTextField(35);
        JPanel body=new JPanel(new BorderLayout(4,5));
        JPanel head=new JPanel(new GridLayout(0,1));head.add(new JLabel(ScientificReference.label(r)));head.add(new JLabel(stain+" → "+m.stainName(p.stain)+" · v"+p.version));
        Properties prior=m.prior(r);
        if(cross&&prior==null)head.add(new JLabel("<html><body width='440'>"+Guidance.warning()+"</body></html>"));
        if(prior!=null)why.setText(prior.getProperty("why",""));
        head.add(new JLabel(t("Observação opcional, sem caminhos pessoais","Optional note, no personal paths")));head.add(why);
        body.add(head,BorderLayout.NORTH);
        ScientificReference summary=new ScientificReference();summary.display(r);body.add(summary,BorderLayout.CENTER);
        if(!repo.dependencies(p).isEmpty())throw new IllegalArgumentException(repo.dependencies(p));
        if(!importing){
            if(ProfileTheme.choose(m.dialog,body,title,m.panel,t("Cancelar","Cancel"),t("Associar à versão salva","Link to saved revision"))==1){
                m.associate(r,why.getText(),true);
                ProfileTheme.choose(m.dialog,title,title,m.panel,t("Fechar","Close"));
            }
            return;
        }
        Profile draft=p.copy();draft.values.clear();draft.values.putAll(m.values());
        DefaultTableModel data=model(repo,draft,r);
        for(int i=0;i<data.getRowCount();i++){
            String k=DetectionProfiles.DIMENSIONS[i];
            data.setValueAt(ParameterLabels.label(k),i,3);
            data.setValueAt(k.contains(".min.")?t("Mínimo","Minimum"):t("Máximo","Maximum"),i,1);
            data.setValueAt(m.originName(""+data.getValueAt(i,6)),i,6);
        }
        JTable table=new JTable(data){
            public String getToolTipText(java.awt.event.MouseEvent e){
                int i=rowAtPoint(e.getPoint()),j=columnAtPoint(e.getPoint());
                return i<0||j<0?null:Objects.toString(getValueAt(i,j),"");
            }
        };
        table.setRowHeight(22);table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);table.getTableHeader().setReorderingAllowed(false);
        table.putClientProperty("terminateEditOnFocusLost",true);
        int[] widths={52,127,80,195,75,75,140,90,70,215};
        for(int j=0;j<widths.length;j++)table.getColumnModel().getColumn(j).setPreferredWidth(widths[j]);
        Dimension screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().getSize();
        table.setPreferredScrollableViewportSize(new Dimension(Math.min(1100,screen.width-140),176));
        JPanel lower=new JPanel(new BorderLayout(3,3));lower.add(new JScrollPane(table));
        JPanel checks=new JPanel(new GridLayout(0,1));
        JCheckBox confirm=new JCheckBox(t("Confirmo espécie, fase, método, unidades e extremos observados como candidatos.","I confirm species, phase, method, units and observed extremes as candidates."));
        JCheckBox general=new JCheckBox(t("Confirmo o alcance geral dos limites sem fase específica.","I confirm general applicability of limits without a specific phase."));
        checks.add(confirm);checks.add(general);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.TRAILING));
        JButton apply=m.panel.icon("draft-apply","Aplicar à edição","Apply to draft","lucide/check",()->{}),cancel=m.panel.icon("draft-cancel","Cancelar","Cancel","lucide/circle-x",()->{});
        actions.add(cancel);actions.add(apply);checks.add(actions);lower.add(checks,BorderLayout.SOUTH);body.add(lower,BorderLayout.SOUTH);
        JDialog dialog=new JDialog(m.dialog,title,Dialog.ModalityType.APPLICATION_MODAL);PluginWindowIcon.apply(dialog);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialog.setContentPane(new JScrollPane(body));
        Runnable enable=()->{
            boolean selected=false,global=false;
            for(int i=0;i<8;i++)if(Boolean.TRUE.equals(data.getValueAt(i,0))){selected=true;global|=!DetectionProfiles.DIMENSIONS[i].contains("post_cooling");}
            apply.setEnabled(selected&&confirm.isSelected()&&(!global||general.isSelected()));
        };
        data.addTableModelListener(e->enable.run());confirm.addActionListener(e->enable.run());general.addActionListener(e->enable.run());enable.run();
        cancel.addActionListener(e->dialog.dispose());
        apply.addActionListener(ev->{
            try{
                if(table.isEditing()&&!table.getCellEditor().stopCellEditing())return;
                store.requireCurrent(r);
                List<Properties> group=new ArrayList<>();StringBuilder changes=new StringBuilder();
                for(int i=0;i<8;i++)if(Boolean.TRUE.equals(data.getValueAt(i,0))){
                    String k=DetectionProfiles.DIMENSIONS[i];double value=Double.parseDouble((""+data.getValueAt(i,7)).trim().replace(',','.'));
                    Properties event=ProfileTrail.proposal(repo,p,r,why.getText(),k,draft.values.get(k),value,true);
                    event.setProperty("confirmed","species, phase, axes, units, observed extremes");
                    event.setProperty("scope",k.contains("post_cooling")?"post-cooling":"general");
                    event.setProperty("previous.effective",Objects.toString(data.getValueAt(i,5),""));
                    event.setProperty("previous.origin",repo.origin(draft,k));
                    changes.append(ParameterLabels.label(k)+" : "+Objects.toString(data.getValueAt(i,5),"—")+" → "+value+" "+ProfileTrail.unit(k)+"\n");
                    group.add(event);
                }
                if(group.isEmpty()||!apply.isEnabled())return;
                if(ProfileTheme.choose(dialog,changes.toString(),t("Confirmar substituições","Confirm replacements"),m.panel,t("Cancelar","Cancel"),t("Substituir na edição","Replace in draft"))!=1)return;
                m.applyImport(group);dialog.dispose();
            }catch(Exception e){ProfileTheme.choose(dialog,e.getMessage(),title,m.panel,t("Fechar","Close"));}
        });
        ProfileTheme.tree(dialog.getContentPane(),m.panel);dialog.pack();
        dialog.setSize(Math.min(screen.width-36,dialog.getWidth()+24),Math.min(screen.height-36,dialog.getHeight()+12));
        dialog.setLocationRelativeTo(m.dialog);dialog.setVisible(true);
    }
}
