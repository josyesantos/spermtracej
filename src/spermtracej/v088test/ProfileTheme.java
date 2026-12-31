package spermtracej.v088test;
import java.awt.*;
import javax.swing.*;
import javax.swing.table.JTableHeader;
import javax.swing.text.JTextComponent;

/** Colors are local to the profile and reference windows. */
final class ProfileTheme {
    static void apply(Component c,SpermPanel t){
        Color bg=t.token("panel"),fg=t.color(2),selection=t.token("accent");
        if(c instanceof JLabel)c.setForeground(fg);
        if(c instanceof JOptionPane||c instanceof JTabbedPane||c instanceof JPanel||c instanceof JScrollPane||c instanceof JViewport||c instanceof JComboBox||c instanceof JList||c instanceof JTable||c instanceof JTableHeader||c instanceof JTextComponent||c instanceof JCheckBox){
            c.setBackground(bg);c.setForeground(fg);
        }
        Color ink=ReportSelectors.ink(t,selection,true);
        if(c instanceof JComboBox){
            JComboBox combo=(JComboBox)c;javax.accessibility.Accessible popup=combo.getUI().getAccessibleChild(combo,0);
            if(popup instanceof javax.swing.plaf.basic.BasicComboPopup){
                JList list=((javax.swing.plaf.basic.BasicComboPopup)popup).getList();
                list.setBackground(bg);list.setForeground(fg);list.setSelectionBackground(selection);list.setSelectionForeground(ink);
            }
        }
        if(c instanceof JTable){JTable table=(JTable)c;table.setSelectionBackground(selection);table.setSelectionForeground(ink);table.setGridColor(t.token("border"));
            if(table.getTableHeader()!=null){table.getTableHeader().setBackground(t.color(1));table.getTableHeader().setForeground(fg);}}
        if(c instanceof JList){JList list=(JList)c;list.setSelectionBackground(selection);list.setSelectionForeground(ink);}
        if(c instanceof JTextComponent)((JTextComponent)c).setCaretColor(fg);
    }
    static int choose(Component owner,Object content,String title,SpermPanel theme,String... options){
        JOptionPane pane=new JOptionPane(content,JOptionPane.PLAIN_MESSAGE,JOptionPane.DEFAULT_OPTION,null,options,options[0]);
        JDialog dialog=pane.createDialog(owner,title);PluginWindowIcon.apply(dialog);tree(pane,theme);
        dialog.setVisible(true);dialog.dispose();return java.util.Arrays.asList(options).indexOf(pane.getValue());
    }
    static int confirm(Component owner,Object content,String title,SpermPanel theme){
        return choose(owner,content,title,theme,theme.t("Confirmar","Confirm"),theme.t("Cancelar","Cancel"));
    }
    static void tree(Component c,SpermPanel t){apply(c,t);if(c instanceof Container)for(Component child:((Container)c).getComponents())tree(child,t);}
}
