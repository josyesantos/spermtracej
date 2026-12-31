package spermtracej.v088test;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.MathContext;
import javax.swing.*;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.table.*;

/** Report presentation only. Scientific quantities retain their stored precision. */
final class ReportAppearance {
    static String count(int n, String onePt, String manyPt, String oneEn, String manyEn){
        String unit = UiText.english ? (n == 1 ? oneEn : manyEn) : (n == 1 ? onePt : manyPt);
        return n + " " + unit;
    }
    static String measureCounts(int included,int complete){
        return UiText.english?"Four valid measurements: "+complete+" · To review: "+(included-complete):
            "Quatro medidas válidas: "+complete+" · Para revisão: "+(included-complete);
    }
    static String scale(double length,boolean english){
        String value=BigDecimal.valueOf(length).round(MathContext.DECIMAL64).stripTrailingZeros().toPlainString();
        return (english?value:value.replace('.',','))+" µm";
    }
    static String units(AnalysisPlan.Unit unit,int n,boolean english){
        String[] names;
        if(english)names=n==1?new String[]{"cell","image","ejaculate","animal"}:new String[]{"cells","images","ejaculates","animals"};
        else names=n==1?new String[]{"célula","imagem","ejaculado","animal"}:new String[]{"células","imagens","ejaculados","animais"};
        return n+" "+names[unit.ordinal()];
    }
    static String fullTip(String value){
        if(value.length()<=84 && !value.regionMatches(true,0,"<html>",0,6))return value;
        String safe=value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
        return "<html><div style='width:360px'>"+safe+"</div></html>";
    }
    static JTable table(TableModel model){
        JTable table=new JTable(model){
            @Override public String getToolTipText(MouseEvent e){
                int row=rowAtPoint(e.getPoint()),col=columnAtPoint(e.getPoint());
                if(row>=0&&col>=0&&getValueAt(row,col) instanceof String)return fullTip((String)getValueAt(row,col));
                return super.getToolTipText(e);
            }
        };
        table.setTableHeader(new JTableHeader(table.getColumnModel()){
            @Override public String getToolTipText(MouseEvent e){
                int col=columnAtPoint(e.getPoint());
                return col<0?null:fullTip(String.valueOf(getColumnModel().getColumn(col).getHeaderValue()));
            }
        });
        ToolTipManager.sharedInstance().registerComponent(table);
        ToolTipManager.sharedInstance().registerComponent(table.getTableHeader());
        return table;
    }
    static final class Tabs extends BasicTabbedPaneUI {
        final SpermPanel theme;
        static final int ARC=14;
        Tabs(SpermPanel theme){this.theme=theme;}
        @Override protected void paintTabBackground(Graphics g,int placement,int index,int x,int y,int w,int h,boolean selected){
            paintSurface(g,theme,x,y,w,h,selected,selected?theme.color(1):theme.token("panel"));
        }
        static void paintSurface(Graphics g,SpermPanel theme,int x,int y,int w,int h,boolean selected,Color fill){
            Graphics2D p=(Graphics2D)g.create();
            try{
                p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                p.setColor(fill);
                p.fillRoundRect(x+2,y+2,w-5,h-4,ARC,ARC);
                p.setColor(selected?theme.color(3):theme.token("border"));
                p.setStroke(new BasicStroke(selected?2f:1f));
                p.drawRoundRect(x+2,y+2,w-5,h-4,ARC,ARC);
            }finally{p.dispose();}
        }
        @Override protected void paintTabBorder(Graphics g,int side,int index,int x,int y,int w,int h,boolean selected){}
    }
}
