package spermtracej.v088test;

import java.awt.*;
import javax.swing.*;
import javax.swing.text.View;

/** Inspector grows vertically and always lays out at the viewport width. */
final class PropertyPane extends JPanel implements Scrollable {
    PropertyPane(){super(new BorderLayout(3,3));setOpaque(false);}
    public Dimension getPreferredScrollableViewportSize(){return new Dimension(340,420);}
    public boolean getScrollableTracksViewportWidth(){return true;}
    public boolean getScrollableTracksViewportHeight(){return false;}
    public int getScrollableUnitIncrement(Rectangle visible,int axis,int dir){return 22;}
    public int getScrollableBlockIncrement(Rectangle visible,int axis,int dir){return Math.max(22,visible.height-22);}
    static JTextArea line(String text,SpermPanel theme,boolean bold){
        JTextArea label=new JTextArea(text){
            public Dimension getPreferredSize(){
                JViewport port=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);
                int width=port==null||port.getWidth()<1?312:Math.max(32,port.getWidth()-16);
                View view=getUI().getRootView(this);view.setSize(width,Integer.MAX_VALUE);
                return new Dimension(width,(int)Math.ceil(view.getPreferredSpan(View.Y_AXIS))+2);
            }
            public Dimension getMaximumSize(){return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);}
            public Dimension getMinimumSize(){return new Dimension(1,getPreferredSize().height);}
        };
        label.setEditable(false);label.setLineWrap(true);label.setWrapStyleWord(true);label.setOpaque(false);
        label.setBorder(null);label.setFont(theme.font(13,bold));label.setForeground(theme.color(2));label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }
}
