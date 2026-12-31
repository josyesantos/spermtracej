package spermtracej.v088test;

import java.awt.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.plaf.basic.BasicToggleButtonUI;

/** Local painters for report selectors. The platform retains keyboard actions and selection. */
final class ReportSelectors {
    static Color fill(SpermPanel theme,boolean enabled,boolean selected,boolean hover){
        if(!enabled)return theme.color(1);
        if(selected)return theme.color(1);
        return hover?SpermPanel.mix(theme.color(1),theme.token("panel")):theme.token("panel");
    }
    static Color ink(SpermPanel theme,Color background,boolean enabled){
        Color preferred=enabled?theme.color(2):theme.token("secondary");
        double a=SpermPanel.luminance(preferred)+0.05,b=SpermPanel.luminance(background)+0.05;
        return Math.max(a,b)/Math.min(a,b)>=4.5?preferred:SpermPanel.reportInk(background);
    }
    static void stateMarks(Graphics g,int x,int y,int width,int height,Color ink,
                           boolean enabled,boolean selected,boolean focus){
        Graphics2D pen=(Graphics2D)g.create();
        try{
            pen.setColor(ink);
            if(enabled && focus){
                pen.fillRoundRect(x+width/2-7,y+height-5,14,2,2,2);
            }
        }finally{pen.dispose();}
    }
    static boolean keyboardFocus(JComponent c){
        return c.hasFocus()&&!Boolean.TRUE.equals(c.getClientProperty("pointerFocus"));
    }
    static void watchFocus(JComponent c){
        c.addMouseListener(new java.awt.event.MouseAdapter(){
            public void mousePressed(java.awt.event.MouseEvent e){c.putClientProperty("pointerFocus",true);c.repaint();}
        });
        c.addKeyListener(new java.awt.event.KeyAdapter(){
            public void keyPressed(java.awt.event.KeyEvent e){c.putClientProperty("pointerFocus",null);c.repaint();}
        });
        c.addFocusListener(new java.awt.event.FocusAdapter(){
            public void focusLost(java.awt.event.FocusEvent e){c.putClientProperty("pointerFocus",null);c.repaint();}
        });
    }
    static final class Mode extends JToggleButton {
        final SpermPanel theme;
        final JLabel caption;
        Mode(ReportsWindow w,String text){
            super(text);theme=w.theme;
            setUI(new BasicToggleButtonUI());
            caption=theme.label(text,13,true);
            setLayout(new GridBagLayout());add(caption);
            watchFocus(this);
            setOpaque(false);setContentAreaFilled(false);setFocusPainted(false);setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(5,10,5,10));setMargin(new Insets(5,10,5,10));
            getModel().addChangeListener(e->style());style();
        }
        void style(){
            Color bg=fill(theme,isEnabled(),isSelected(),getModel().isRollover()||getModel().isPressed());
            setBackground(bg);setForeground(ink(theme,bg,isEnabled()));setFont(theme.font(13,true));caption.setForeground(getForeground());
        }
        @Override protected void paintComponent(Graphics g){
            Graphics2D a=(Graphics2D)g.create();
            a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            ReportAppearance.Tabs.paintSurface(a,theme,0,0,getWidth(),getHeight(),isSelected(),getBackground());
            stateMarks(a,0,0,getWidth(),getHeight(),getForeground(),isEnabled(),isSelected(),keyboardFocus(this));
            a.dispose(); // The child JLabel paints the caption, as on the main tabs.
        }
    }
    static final class Sections extends BasicTabbedPaneUI {
        final SpermPanel theme;
        Sections(SpermPanel theme){this.theme=theme;}
        boolean enabled(int i){return tabPane.isEnabled()&&tabPane.isEnabledAt(i);}
        Color background(int i,boolean selected){return fill(theme,enabled(i),selected,i==getRolloverTab());}
        @Override protected void setRolloverTab(int index){
            int old=getRolloverTab();super.setRolloverTab(index);if(old!=index&&tabPane!=null)tabPane.repaint();
        }
        @Override protected void paintTabBackground(Graphics g,int side,int i,int x,int y,int w,int h,boolean selected){
            Component caption=tabPane.getTabComponentAt(i);
            if(caption!=null)caption.setForeground(ink(theme,background(i,selected),enabled(i)));
            ReportAppearance.Tabs.paintSurface(g,theme,x,y,w,h,selected,background(i,selected));
        }
        @Override protected void paintTabBorder(Graphics g,int side,int i,int x,int y,int w,int h,boolean selected){

            stateMarks(g,x,y,w,h,ink(theme,background(i,selected),enabled(i)),enabled(i),selected,
                keyboardFocus(tabPane)&&getFocusIndex()==i);
        }
        @Override protected void paintFocusIndicator(Graphics g,int side,Rectangle[] rects,int i,Rectangle icon,Rectangle text,boolean selected){
            // The local border painter uses the same contrast pair as the tab label.
        }
    }
}
