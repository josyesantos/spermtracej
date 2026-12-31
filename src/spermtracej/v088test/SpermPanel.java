package spermtracej.v088test;

import ij.Prefs;
import ij.ImagePlus;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.*;
import java.awt.datatransfer.StringSelection;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.security.CodeSource;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicSliderUI;

/** Desktop review panel. Rebuilding the view never changes an ImageJ selection. */
final class SpermPanel {
    final Sperm_Morphometry app;
    // Cinza Original is intentionally byte-for-byte the palette already shipped in 0.8.1.
    private static final Color[][] THEMES={colors("F5F6F7","E8EBEE","4B4F55","8A949E","788590")};
    private static final Color[][] NIGHT={colors("2F343C","3C424B","EDF1F4","788590","4B535E")};
    private static final String[] PALETTE_NAMES={"Cinza · Original","Azul","Rosa","Verde","Argila"};
    private static final String[][] LIGHT_TOKENS={
        null,
        {"F3F7FA","E6EEF4","223746","6F91AA","D2E0E9","DEE9F0","516679","C3D4DF","E2EEF5","7397AE","365F7A","8697A3"},
        {"FBF7F9","F5E9F0","3E2F38","AD7D95","EAD5E1","F0E1E9","6D5462","DFC8D4","F5E8EF","B8829C","765066","A4969E"},
        {"F4F8F5","E9F1EA","24392D","7EA18A","D2E3D5","DEEBE0","53695B","C5D9CA","E6F0E8","80A78C","416A51","94A99B"},
        {"FAF7F4","F4EAE2","40332B","B28C78","E8D8CB","EDE0D6","725C51","DFCBBE","F6EAE0","B68E75","785744","AB9B91"}
    };
    private static final String[][] DARK_TOKENS={
        null,
        {"28333D","4E6371","F2F6F8","91AABD","5C7481","455C6B","CED8DF","607580","425665","A8C2D0","536B7C","99A9B4"},
        {"393239","6A5663","F8F4F6","C6A1B0","7B6571","5D4D59","E2D6DB","87707D","65515F","E2B8C8","806573","B5A5AD"},
        {"2C3732","5C7062","F4F7F4","A4BDAA","6C8270","526458","D8E1D9","748779","4C6252","BDCFBF","67806E","AAB9AC"},
        {"39332F","715B50","F9F5F1","CFAD96","816A5C","615047","E6DAD0","8F7768","675348","DFC0AA","896D5C","BDB0A5"}
    };
    private static final String[] LIGHT_PANELS={null,"FFFFFF","FFFFFF","FFFFFF","FFFFFF"};
    private static final String[] DARK_PANELS={null,"354550","4A3E47","3D4D43","4B403A"};
    static final String RELEASE=readImplementationVersion();
    private boolean night=Prefs.get("asma.sperm.night",false);
    private int palette=Math.max(0,Math.min(4,(int)Prefs.get("asma.sperm.palette",0)));
    private int fontDelta=Math.max(-2,Math.min(4,(int)Prefs.get("asma.sperm.fontDelta",0)));
    private static final Font BASE=loadFont("Regular",Font.PLAIN);
    private static final Font BOLD=loadFont("Bold",Font.BOLD);
    private JButton appearanceButton;
    private JPopupMenu appearancePopup;
    JLabel zoomLabel;
    JButton pointerButton;
    private JPanel content;
    JPanel root;
    private JPanel guidanceCard;
    private JPanel guidanceBody,guidanceStripe,guidanceText;
    private String guideMessage;
    private JLabel guidanceIcon;
    private JButton newHeadButton,drawHeadButton,editOutlineButton,editLengthButton,editWidthButton,acceptButton,rejectButton; JButton calibrateButton;
    JDialog debugDialog;
    JTextArea debugArea;


    SpermPanel(Sperm_Morphometry app){
        this.app=app;
        UiText.english=Prefs.get("asma.sperm.english",false);
    }
    private static String readImplementationVersion(){
        try{
            CodeSource source=SpermPanel.class.getProtectionDomain().getCodeSource();
            URL location=source==null?null:source.getLocation();
            if(location!=null&&"file".equalsIgnoreCase(location.getProtocol())){
                File file=new File(location.toURI());
                if(file.isFile()){
                    try(JarFile jar=new JarFile(file)){
                        Manifest manifest=jar.getManifest();
                        if(manifest!=null){
                            String version=manifest.getMainAttributes().getValue(Attributes.Name.IMPLEMENTATION_VERSION);
                            if(version!=null&&!version.trim().isEmpty())return version.trim();
                        }
                    }
                }
            }
        }catch(Exception ignored){/* Package metadata is also available to manifest-aware loaders. */}
        Package pluginPackage=SpermPanel.class.getPackage();
        String version=pluginPackage==null?null:pluginPackage.getImplementationVersion();
        return version==null?"":version.trim();
    }
    static Color[] colors(String... hex){
        Color[] c=new Color[hex.length];
        for(int i=0;i<hex.length;i++)c[i]=Color.decode("#"+hex[i]);
        return c;
    }
    private static String uiFontFamily(){
        java.util.Set<String> names=new java.util.HashSet<String>(java.util.Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for(String candidate:new String[]{"Segoe UI","Inter","Source Sans 3","Source Sans Pro","SansSerif"})if(names.contains(candidate))return candidate;
        return "Dialog";
    }
    static Font loadFont(String weight,int style){return new Font(uiFontFamily(),style,14);}
    static {System.setProperty("awt.useSystemAAFontSettings","on");System.setProperty("swing.aatext","true");UIManager.put("swing.aatext",Boolean.TRUE);}
    private BufferedImage tintedLogo(BufferedImage source){
        if(source==null)return null;int rgb=color(2).getRGB()&0x00ffffff;BufferedImage out=new BufferedImage(source.getWidth(),source.getHeight(),BufferedImage.TYPE_INT_ARGB);
        for(int y=0;y<source.getHeight();y++)for(int x=0;x<source.getWidth();x++){int argb=source.getRGB(x,y),alpha=(argb>>>24)&255;out.setRGB(x,y,(alpha<<24)|rgb);}return out;
    }
    Color color(int index){
        if(palette==0)return (night?NIGHT:THEMES)[0][index];
        String[] t=(night?DARK_TOKENS:LIGHT_TOKENS)[palette];
        int[] map={0,1,2,3,4};return Color.decode("#"+t[map[index]]);
    }
    Color token(String key){
        if(palette==0){
            if("instructionStripe".equals(key))return color(3);
            if("instruction".equals(key))return color(1);
            if("border".equals(key))return color(3);
            if("section".equals(key))return mix(color(1),color(3));
            if("secondary".equals(key))return color(3);
            if("disabled".equals(key))return color(4);
            if("panel".equals(key))return color(0);
            return color(1);
        }
        if("panel".equals(key))return Color.decode("#"+(night?DARK_PANELS:LIGHT_PANELS)[palette]);
        String[] t=(night?DARK_TOKENS:LIGHT_TOKENS)[palette];
        int ix="section".equals(key)?5:"secondary".equals(key)?6:"border".equals(key)?7:"instruction".equals(key)?8:"instructionStripe".equals(key)?9:"accentDark".equals(key)?10:"disabled".equals(key)?11:"panel".equals(key)?0:1;
        return Color.decode("#"+t[ix]);
    }
    Font font(float size,boolean bold){return (bold?BOLD:BASE).deriveFont(size+fontDelta);}
    String t(String pt,String en){return UiText.english?en:pt;}
    int currentPalette(){return palette;}
    boolean isNightMode(){return night;}
    int currentFontDelta(){return fontDelta;}
    String themeSignature(){return palette+":"+night+":"+fontDelta+":"+UiText.english;}
    void setAppearance(int selectedPalette,boolean dark){palette=Math.max(0,Math.min(4,selectedPalette));night=dark;Prefs.set("asma.sperm.night",night);Prefs.set("asma.sperm.palette",(double)palette);render();}
    void adjustFont(int direction){changeFont(direction);}
    JPanel stack(){JPanel p=new JPanel();p.setOpaque(false);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
    JPanel row(int columns){JPanel p=new JPanel(new GridLayout(1,columns,5,0));p.setOpaque(false);return p;}
    JLabel label(String s,float size,boolean bold){
        JLabel l=new JLabel(s);l.setFont(font(size,bold));l.setForeground(color(2));return l;
    }
    JLabel secondaryLabel(String s,float size,boolean bold){
        JLabel l=new JLabel(s);l.setFont(font(size,bold));l.setForeground(token("secondary"));return l;
    }
    JPanel footerControls(JPanel controls,int anchor){
        JPanel slot=new JPanel(new GridBagLayout());slot.setOpaque(false);
        GridBagConstraints position=new GridBagConstraints();position.weightx=1;position.anchor=anchor;
        slot.add(controls,position);return slot;
    }
    void append(JPanel parent,JComponent c,int gap){
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        Dimension d=c.getPreferredSize();c.setMaximumSize(new Dimension(Integer.MAX_VALUE,d.height));
        parent.add(c);if(gap>0)parent.add(Box.createVerticalStrut(gap));
    }
    JButton action(String id,String text,String icon,boolean strong,Sperm_Morphometry.Action fn){
        JButton b=new SoftButton(text,icon,strong);
        b.setName(id);b.getAccessibleContext().setAccessibleName(text);
        String key="accept".equals(id)?"Enter":"reject".equals(id)?"Delete / Backspace / Esc":"project-save".equals(id)?"Ctrl+S":null;
        b.setToolTipText(key==null?text:text+" ("+key+")");
        b.addActionListener(e->{try{fn.run();}catch(Exception ex){app.debugError(id,ex);reportError(ex.getMessage());ij.IJ.error("SpermTraceJ",ex.getMessage());}});
        return b;
    }
    class SoftButton extends JButton {
        private String fullCaption;
        void drawingAction(String text,String icon,String shortcut){
            if(text.equals(fullCaption))return;
            fullCaption=text;
            setText(text);
            setIcon(new PanelIcon(icon));
            setToolTipText(text+shortcut);
            getAccessibleContext().setAccessibleName(text);
            setBounds(getBounds());
        }
        @Override public void setBounds(int x,int y,int w,int h){
            super.setBounds(x,y,w,h);
            if(w<=0||getName()==null||getIcon()==null)return;
            String shortText;
            switch(getName()){
                case "axis":shortText=t("Compr.","Length");break;
                case "draw-head":shortText=app.drawHeadMode?t("Reiniciar","Restart"):t("Desenhar","Draw");break;
                case "new":shortText=app.drawHeadMode?t("Cancelar","Cancel"):t("Nova","New");break;
                case "prev":shortText=t("Anterior","Previous");break;
                case "next":shortText=t("Próxima","Next");break;
                default:return;
            }
            if(fullCaption==null)fullCaption=getText();
            Insets margin=getInsets();
            int need=getFontMetrics(getFont()).stringWidth(fullCaption)+margin.left+margin.right+4;
            if(getHorizontalTextPosition()!=SwingConstants.CENTER)need+=getIcon().getIconWidth()+getIconTextGap();
            String caption=w<need?shortText:fullCaption;
            if(!caption.equals(getText())){
                setText(caption);
            }
        }
        private static final long serialVersionUID=1L;
        final boolean strong;
        SoftButton(String text,String icon,boolean strong){
            super(text);this.strong=strong;
            if(icon!=null)setIcon(new PanelIcon(icon));
            setFont((strong?BOLD:BASE).deriveFont(13f+fontDelta));setForeground(strong?(night?color(0):Color.WHITE):color(2));
            setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);
            setIconTextGap(5);setMargin(new Insets(3,7,3,7));setBorder(new EmptyBorder(3,7,3,7));
            setPreferredSize(new Dimension(140,34+Math.max(0,fontDelta)));setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        protected void paintComponent(Graphics g){
            Graphics2D a=(Graphics2D)g.create();a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            if(Boolean.TRUE.equals(getClientProperty("reportPrimary"))){
                Color fill=isEnabled()?color(3):color(1);
                Color ink=reportInk(fill);
                if(isEnabled() && (getModel().isRollover() || getModel().isPressed())){
                    fill=mix(fill,ink);
                    ink=reportInk(fill);
                }
                setForeground(isEnabled()?ink:token("secondary"));
                a.setColor(fill);
                a.fillRoundRect(1,1,getWidth()-2,getHeight()-2,9,9);
                a.setColor(isEnabled()?ink:token("border"));
                a.drawRoundRect(1,1,getWidth()-3,getHeight()-3,9,9);
                if(hasFocus() && isEnabled()){
                    a.setStroke(new BasicStroke(2f));
                    a.drawRoundRect(4,4,getWidth()-9,getHeight()-9,6,6);
                }
                a.dispose();
                super.paintComponent(g);
                return;
            }
            String id=getName()==null?"":getName();
            boolean pending=app.selected!=null&&"PENDENTE".equals(app.selected.status);
            boolean active=isSelected();
            boolean featured=Boolean.TRUE.equals(getClientProperty("featured"));
            boolean available=Boolean.TRUE.equals(getClientProperty("available"));
            // Accept is the primary action only while there is a pending proposal/edit.
            // Merely selecting an already accepted cell must not make the button look actionable.
            boolean primary=id.equals("accept")&&pending;
            Color fill=primary?color(3):night?color(4):color(1);
            if(id.startsWith("section-"))fill=token("panel");
            if(featured)fill=mix(color(1),color(3));
            if(active)fill=color(3);
            setForeground((primary||active)?contrastForeground(fill):color(2));
            if(isEnabled()&&(getModel().isPressed()||getModel().isRollover()))fill=mix(fill,color(3));
            a.setColor(fill);a.fillRoundRect(1,1,getWidth()-2,getHeight()-2,9,9);
            if(available||active||hasFocus()){
                a.setColor(active?color(2):color(3));a.setStroke(new BasicStroke(active?2f:1.4f));
                a.drawRoundRect(1,1,getWidth()-3,getHeight()-3,9,9);
            }
            a.dispose();super.paintComponent(g);
        }
    }
    private static double linearChannel(int channel){
        double value=channel/255.0;
        return value<=0.04045 ? value/12.92 : Math.pow((value+0.055)/1.055,2.4);
    }
    static double luminance(Color fill){
        return 0.2126*linearChannel(fill.getRed())+0.7152*linearChannel(fill.getGreen())+0.0722*linearChannel(fill.getBlue());
    }
    static Color reportInk(Color fill){
        return luminance(fill)>0.179 ? Color.BLACK : Color.WHITE;
    }
    private Color contrastForeground(Color bg){
        double luminance=(0.2126*bg.getRed()+0.7152*bg.getGreen()+0.0722*bg.getBlue())/255.0;
        return luminance>0.58?new Color(42,44,47):Color.WHITE;
    }
    static Color mix(Color a,Color b){return new Color((a.getRed()+b.getRed())/2,(a.getGreen()+b.getGreen())/2,(a.getBlue()+b.getBlue())/2);}
    JButton icon(String id,String pt,String en,String symbol,Sperm_Morphometry.Action fn){
        JButton b=action(id,"",symbol,false,fn);b.setPreferredSize(new Dimension(32,27));
        b.setToolTipText(t(pt,en));b.getAccessibleContext().setAccessibleName(t(pt,en));return b;
    }
    JButton editorAction(String id,String pt,String en,String symbol,Sperm_Morphometry.Action fn){
        JButton b=action(id,t(pt,en),symbol,false,fn);
        b.setVerticalTextPosition(SwingConstants.BOTTOM);b.setHorizontalTextPosition(SwingConstants.CENTER);
        b.setIconTextGap(4);b.setFont(font(14,true));b.setBorder(new EmptyBorder(5,6,5,6));b.setPreferredSize(new Dimension(114,56));
        b.setToolTipText(t(pt,en));b.getAccessibleContext().setAccessibleName(t(pt,en));return b;
    }
    void pair(JPanel p,JButton a,JButton b,int gap){JPanel r=new JPanel(new GridLayout(1,2,9,0));r.setOpaque(false);r.add(a);r.add(b);append(p,r,gap);}
    JPanel sectionHeading(String pt,String en){
        JPanel heading=new JPanel(new BorderLayout(8,0));heading.setOpaque(false);
        JLabel tag=label(t(pt,en),14,true);tag.setOpaque(true);
        tag.setBackground(mix(color(1),color(3)));tag.setBorder(new EmptyBorder(1,7,2,7));
        heading.add(tag,BorderLayout.WEST);
        JPanel rule=new JPanel(new GridBagLayout());rule.setOpaque(false);
        JSeparator line=new JSeparator();line.setForeground(color(3));
        GridBagConstraints constraints=new GridBagConstraints();constraints.weightx=1;constraints.fill=GridBagConstraints.HORIZONTAL;
        rule.add(line,constraints);heading.add(rule,BorderLayout.CENTER);
        heading.setPreferredSize(new Dimension(180,21));return heading;
    }
    void section(JPanel p,String pt,String en){append(p,sectionHeading(pt,en),0);}

    JButton cellVisibilityButton;
    void setPointerButton(boolean selected){if(pointerButton!=null)pointerButton.setSelected(selected);}
    void refreshDebug(){if(debugArea!=null&&debugDialog!=null&&debugDialog.isShowing()){debugArea.setText(app.debugReport());debugArea.setCaretPosition(debugArea.getDocument().getLength());}}
    String cellVisibilityLabel(){return app.showCells?t("Ocultar células","Hide cells"):t("Mostrar células","Show cells");}

    private final boolean[] expandedSections={true,true,true};
    private JButton projectHeader;
    JDialog drawer;
    private String drawerKind;
    private JPanel reviewRows;
    private JPanel accordion(int index,String pt,String en,String symbol){
        JPanel body=stack();
        JButton header=action("section-"+index,"",symbol,false,()->{});
        if(index==0)projectHeader=header;
        header.setHorizontalAlignment(SwingConstants.LEFT);
        String title=t(pt,en);
        header.setText(title);
        header.setToolTipText(title);header.getAccessibleContext().setAccessibleName(title);
        header.setFont(font(14,true));
        JLabel chevron=new JLabel(new PanelIcon(expandedSections[index]?"lucide/chevron-up":"lucide/chevron-down"));
        chevron.setForeground(color(2));header.setLayout(new BorderLayout());header.add(chevron,BorderLayout.EAST);
        header.addActionListener(event->{
            expandedSections[index]=!expandedSections[index];
            body.setVisible(expandedSections[index]);
            chevron.setIcon(new PanelIcon(expandedSections[index]?"lucide/chevron-up":"lucide/chevron-down"));
            content.revalidate();content.repaint();
        });
        header.setPreferredSize(new Dimension(140,28));header.setFont(font(14,true));append(content,header,0);body.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.setVisible(expandedSections[index]);content.add(body);content.add(Box.createVerticalStrut(1));
        return body;
    }
    void expandProjectOnOpen(){
        if(!expandedSections[0]&&projectHeader!=null)projectHeader.doClick(0);
    }
    void closeDrawer(){
        if(drawer!=null){drawer.dispose();if(app.frame.isShowing())app.frame.requestFocus();}
        drawer=null;drawerKind=null;reviewRows=null;
    }
    void toggleDrawer(String kind){
        if(kind.equals(drawerKind)&&drawer!=null&&drawer.isShowing()){drawer.toFront();return;}
        openDrawer(kind);
    }
    void toggleAppearance(){
        if(appearancePopup!=null&&appearancePopup.isVisible()){appearancePopup.setVisible(false);appearancePopup=null;return;}
        JPopupMenu popup=buildAppearancePopup();
        popup.show(appearanceButton,appearanceButton.getWidth()-popup.getPreferredSize().width,-popup.getPreferredSize().height-3);
        Component first=popup.getComponentCount()>1?popup.getComponent(0):popup;
        SwingUtilities.invokeLater(()->first.requestFocusInWindow());
    }
    JPopupMenu buildAppearancePopup(){
        JPopupMenu popup=new JPopupMenu();popup.setName("appearance-drawer");popup.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(token("border")),new EmptyBorder(7,8,7,8)));
        popup.setBackground(color(0));popup.setLightWeightPopupEnabled(false);appearancePopup=popup;
        JPanel body=new JPanel();body.setOpaque(false);body.setLayout(new BoxLayout(body,BoxLayout.Y_AXIS));
        JPanel palettes=new JPanel(new FlowLayout(FlowLayout.CENTER,5,0));palettes.setOpaque(false);
        String[] names={t("Cinza Original","Gray Original"),t("Azul","Blue"),t("Rosa","Pink"),t("Verde","Green"),t("Argila","Clay")};
        for(int i=0;i<PALETTE_NAMES.length;i++){
            final int selectedPalette=i;
            JButton choice=new JButton();choice.setName("palette-"+i);choice.setToolTipText(names[i]);choice.getAccessibleContext().setAccessibleName(names[i]);
            choice.setPreferredSize(new Dimension(27,27));choice.setMinimumSize(new Dimension(27,27));choice.setMaximumSize(new Dimension(27,27));choice.setBorderPainted(false);choice.setContentAreaFilled(false);choice.setFocusPainted(false);choice.setOpaque(false);choice.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            choice.putClientProperty("selected",palette==i);
            choice.addActionListener(e->{palette=selectedPalette;Prefs.set("asma.sperm.palette",(double)palette);if(appearancePopup!=null)appearancePopup.setVisible(false);appearancePopup=null;render();});
            choice.setUI(new javax.swing.plaf.basic.BasicButtonUI(){@Override public void paint(Graphics g,JComponent c){Graphics2D a=(Graphics2D)g.create();a.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);int d=17,x=(c.getWidth()-d)/2,y=(c.getHeight()-d)/2;Color swatch=selectedPalette==0?Color.decode(night?"#788590":"#8A949E"):Color.decode("#"+(night?DARK_TOKENS[selectedPalette][3]:LIGHT_TOKENS[selectedPalette][3]));a.setColor(swatch);a.fillOval(x,y,d,d);a.setStroke(new BasicStroke(Boolean.TRUE.equals(c.getClientProperty("selected"))?2f:1f));a.setColor(Boolean.TRUE.equals(c.getClientProperty("selected"))?color(2):token("border"));a.drawOval(x,y,d,d);a.dispose();}});
            palettes.add(choice);
        }
        palettes.setName("appearance-palettes-row");body.add(palettes);body.add(Box.createVerticalStrut(6));
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.CENTER,4,0));controls.setOpaque(false);
        JButton light=action("appearance-light","","lucide/sun-medium",false,()->setMode(false));
        JButton dark=action("appearance-dark","","lucide/moon",false,()->setMode(true));
        JButton smaller=icon("font-less","Diminuir fonte","Decrease font size","lucide/a-arrow-down",()->changeFont(-1));
        JButton larger=icon("font-more","Aumentar fonte","Increase font size","lucide/a-arrow-up",()->changeFont(1));
        light.putClientProperty("available",true);dark.putClientProperty("available",true);light.setSelected(!night);dark.setSelected(night);
        light.setToolTipText(t("Modo claro","Light mode"));dark.setToolTipText(t("Modo escuro","Dark mode"));
        light.getAccessibleContext().setAccessibleName(light.getToolTipText());dark.getAccessibleContext().setAccessibleName(dark.getToolTipText());
        light.setName("appearance-light");dark.setName("appearance-dark");smaller.setName("appearance-font-less");larger.setName("appearance-font-more");
        for(JButton b:new JButton[]{light,dark,smaller,larger}){b.setPreferredSize(new Dimension(34,32));b.setBorder(new EmptyBorder(1,2,1,2));}
        smaller.setEnabled(fontDelta>-2);larger.setEnabled(fontDelta<4);
        controls.add(light);controls.add(dark);controls.add(Box.createHorizontalStrut(7));controls.add(smaller);controls.add(larger);body.add(controls);
        popup.add(body);
        popup.addPopupMenuListener(new javax.swing.event.PopupMenuListener(){public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e){}public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e){if(appearancePopup==popup)appearancePopup=null;}public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e){if(appearancePopup==popup)appearancePopup=null;}});
        return popup;
    }
    private void setMode(boolean dark){night=dark;Prefs.set("asma.sperm.night",night);Prefs.set("asma.sperm.palette",(double)palette);if(appearancePopup!=null)appearancePopup.setVisible(false);appearancePopup=null;render();}
    void openDrawer(String kind){
        closeDrawer();drawerKind=kind;
        boolean color=kind.equals("color");
        String title=color?t("Ajustes de cor","Color adjustments"):t("Revisão de células","Cell review");
        drawer=new JDialog(app.frame,title,false);PluginWindowIcon.apply(drawer);
        drawer.setUndecorated(true);drawer.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JPanel shell=new JPanel(new BorderLayout(0,8));shell.setBackground(color(0));
        shell.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(color(3)),new EmptyBorder(10,10,10,10)));
        JPanel top=new JPanel(new BorderLayout());top.setOpaque(false);top.add(label(title,18,true),BorderLayout.WEST);
        top.add(icon("drawer-close","Fechar gaveta","Close drawer","lucide/circle-x",()->closeDrawer()),BorderLayout.EAST);
        shell.add(top,BorderLayout.NORTH);
        if(color){shell.add(colorControls(),BorderLayout.CENTER);updateColorValues(app.workspace.photo());}
        else{
            reviewRows=stack();JPanel rows=new JPanel(new BorderLayout());rows.setBackground(color(0));rows.add(reviewRows,BorderLayout.NORTH);
            JScrollPane scroller=new JScrollPane(rows);scroller.setBorder(null);scroller.getVerticalScrollBar().setUnitIncrement(20);
            shell.add(scroller,BorderLayout.CENTER);refreshReview();
        }
        drawer.setContentPane(shell);drawer.setSize(color?330:272,color?194:320);
        Rectangle screen=app.frame.getGraphicsConfiguration().getBounds(),panel=app.frame.getBounds();
        int x=panel.x-drawer.getWidth();if(x<screen.x)x=Math.min(panel.x+panel.width,screen.x+screen.width-drawer.getWidth());
        drawer.setLocation(x,Math.min(panel.y+140,screen.y+screen.height-drawer.getHeight()));
        shell.registerKeyboardAction(e->closeDrawer(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        drawer.setVisible(true);
    }
    void refreshReview(){
        if(reviewRows==null)return;
        reviewRows.removeAll();
        if(app.active==null||app.objects(app.active).isEmpty()){
            append(reviewRows,label(t("Nenhuma célula nesta imagem.","No cells in this image."),14,false),2);
        }else{
            for(Sperm_Morphometry.Entry entry:app.objects(app.active)){
                String text=t("Cabeça ","Head ")+entry.id+" · "+UiText.status(entry.status);
                JButton item=action("review-"+entry.id,text,null,entry==app.selected,()->{
                    if(app.axisEditing){app.say(app.lineHint());return;}
                    int index=app.objects(app.active).indexOf(entry);
                    if(index>=0){app.list.setSelectedIndex(index);app.workspace.center();refreshReview();}
                });
                Rectangle rect=entry.roi.getBounds();int padding=6;
                java.awt.image.BufferedImage thumb=new java.awt.image.BufferedImage(44,32,java.awt.image.BufferedImage.TYPE_INT_RGB);
                Graphics2D g=thumb.createGraphics();
                g.drawImage(app.active.getImage(),0,0,44,32,rect.x-padding,rect.y-padding,rect.x+rect.width+padding,rect.y+rect.height+padding,null);g.dispose();
                item.setIcon(new ImageIcon(thumb));item.setHorizontalAlignment(SwingConstants.LEFT);append(reviewRows,item,4);
            }
        }
        reviewRows.revalidate();reviewRows.repaint();
    }
    final JSlider[] colorSliders=new JSlider[3];
    boolean syncingSliders;
    final JLabel[] colorValues=new JLabel[3];
    void editColor(int channel,int direction){
        ImagePlus image=app.workspace.photo();
        if(image==null||image.getBitDepth()!=24||image.getStackSize()!=1){
            app.say(t("Abra uma foto RGB para ajustar a visualização.","Open an RGB photo to adjust its appearance."));return;
        }
        if(channel==3)app.preview.auto(image);
        else if(channel==4)app.preview.reset();
        else app.preview.adjust(image,channel,direction);
        app.rememberColor(image,channel==3?"auto":channel==4?"original":"manual");
        updateColorValues(image);
    }
    void updateColorValues(ImagePlus image){
        for(int i=0;i<3;i++)if(colorValues[i]!=null){
            int n=app.preview.amount(image,i);
            JSlider slider=colorSliders[i];
            if(slider!=null&&!slider.getValueIsAdjusting()&&slider.getValue()!=sliderPosition(i,n)){
                syncingSliders=true;try{slider.setValue(sliderPosition(i,n));}finally{syncingSliders=false;}
            }
            String value=(n>0?"+":"")+n+"%";
            if(!value.equals(colorValues[i].getText()))colorValues[i].setText(value);
        }
    }
    int sliderPosition(int channel,int value){
        double limit=value<0?(channel==1?90:100):(channel==0?100:200);
        return (int)Math.round(value*100/limit);
    }
    int sliderAmount(int channel,int value){
        int limit=value<0?(channel==1?90:100):(channel==0?100:200);
        return (int)Math.round(value*limit/100.0);
    }
    JPanel colorControls(){
        JPanel controls=stack();
        String[] pt={"Brilho","Contraste","Saturação"},en={"Brightness","Contrast","Saturation"};
        for(int i=0;i<3;i++){
            final int channel=i;
            JPanel line=new JPanel(new BorderLayout(2,0));line.setOpaque(false);
            String name=t(pt[i],en[i]);JLabel symbol=new JLabel(new PanelIcon(new String[]{"lucide/sun","lucide/contrast","lucide/droplets"}[i]));
            symbol.setForeground(color(2));symbol.setToolTipText(name);symbol.getAccessibleContext().setAccessibleName(name);line.add(symbol,BorderLayout.WEST);
            JPanel steps=new JPanel(new FlowLayout(FlowLayout.RIGHT,2,0));steps.setOpaque(false);
            colorValues[i]=label("0%",12,false);
            steps.add(colorValues[i]);
            for(int direction:new int[]{-1,1}){
                JButton b=action("color-"+i+"-"+direction,"",direction<0?"lucide/minus":"lucide/plus",false,()->editColor(channel,direction));
                String tip=name+(direction<0?" −":" +");b.setToolTipText(tip);b.getAccessibleContext().setAccessibleName(tip);
                b.setBorder(new EmptyBorder(0,0,0,0));b.setPreferredSize(new Dimension(28,26));steps.add(b);
            }
            JSlider slider=new JSlider(-100,100,0);
            colorSliders[i]=slider;slider.setName("color-slider-"+i);slider.setOpaque(false);
            slider.setPreferredSize(new Dimension(88,25));slider.setToolTipText(name);slider.getAccessibleContext().setAccessibleName(name);
            slider.setUI(new BasicSliderUI(slider){
                public void paintTrack(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(color(3));g.setStroke(new BasicStroke(3f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));int y=trackRect.y+trackRect.height/2;g.drawLine(trackRect.x,y,trackRect.x+trackRect.width,y);g.dispose();}
                public void paintThumb(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setColor(color(1));g.fillOval(thumbRect.x+1,thumbRect.y+1,thumbRect.width-2,thumbRect.height-2);g.setColor(color(2));g.setStroke(new BasicStroke(1.5f));g.drawOval(thumbRect.x+1,thumbRect.y+1,thumbRect.width-2,thumbRect.height-2);g.dispose();}
            });
            slider.addChangeListener(e->{
                if(syncingSliders||slider.getValueIsAdjusting())return;
                ImagePlus image=app.workspace.photo();
                if(image!=null&&image.getBitDepth()==24&&image.getStackSize()==1){
                    app.preview.set(image,channel,sliderAmount(channel,slider.getValue()));app.rememberColor(image,"manual");updateColorValues(image);
                }
            });
            line.add(slider,BorderLayout.CENTER);
            line.add(steps,BorderLayout.EAST);append(controls,line,1);
        }
        JButton auto=action("color-auto","Auto","lucide/sparkles",false,()->editColor(3,0));
        auto.setToolTipText(t("Ajustar brilho, contraste e saturação desta foto","Auto-adjust this photo's brightness, contrast and saturation"));
        JButton reset=action("color-reset",t("Original","Original"),"lucide/image",false,()->editColor(4,0));
        JButton batch=action("color-auto-batch",t("Auto Lote","Auto Batch"),"lucide/wand-sparkles",false,()->new BatchColor(app,this).open());batch.setToolTipText(t("Avaliar cada foto do lote","Adjust each batch photo individually"));
        for(JButton b:new JButton[]{auto,batch,reset}){b.setBorder(new EmptyBorder(0,2,0,2));b.setPreferredSize(new Dimension(120,32));}
        JPanel actions=new JPanel(new GridLayout(1,3,4,0));actions.setOpaque(false);actions.add(auto);actions.add(batch);actions.add(reset);append(controls,actions,0);
        return controls;
    }
    JLabel releaseLabel(){
        JLabel release=label(RELEASE,11,false);
        release.setToolTipText(RELEASE);
        release.setName("release-version");
        release.getAccessibleContext().setAccessibleName(t("Versão ","Version ")+RELEASE);
        release.setHorizontalAlignment(SwingConstants.RIGHT);
        release.setMinimumSize(release.getPreferredSize());
        return release;
    }
    JLabel brandMark(){
        JLabel mark=new JLabel();
        double displayScale=1.0;try{displayScale=Toolkit.getDefaultToolkit().getScreenResolution()/96.0;}catch(Exception ignored){}
        double brandScale=displayScale*(1.0+fontDelta*.05);int brandWidth=(int)Math.round(210*brandScale),brandHeight=(int)Math.round(35*brandScale);
        try(InputStream in=SpermPanel.class.getResourceAsStream("/brand/"+(night?"header_dark":"header_light")+".png")){
            if(in!=null){Image logo=tintedLogo(ImageIO.read(in)).getScaledInstance(brandWidth,brandHeight,Image.SCALE_SMOOTH);mark.setIcon(new ImageIcon(logo));}
        }catch(Exception ignored){}
        mark.setName("brand-header");mark.getAccessibleContext().setAccessibleName("SpermTraceJ");mark.setPreferredSize(new Dimension(brandWidth,brandHeight));return mark;
    }
    JPanel guidance(JLabel message,boolean console){
        JPanel guidanceCard=new JPanel(new BorderLayout());guidanceCard.setOpaque(false);
        JPanel guidanceStripe=new JPanel();guidanceStripe.setBackground(token("instructionStripe"));guidanceStripe.setPreferredSize(new Dimension(5,46));
        JPanel guidanceBody=new JPanel(new BorderLayout(8,0));guidanceBody.setOpaque(true);guidanceBody.setBackground(token("instruction"));guidanceBody.setBorder(new EmptyBorder(4,7,4,7));
        JLabel guidanceIcon=new JLabel(new PanelIcon("lucide/circle-arrow-right"));guidanceIcon.setForeground(nextStepIconColor());guidanceIcon.setPreferredSize(new Dimension(22,22));guidanceIcon.setVerticalAlignment(SwingConstants.TOP);
        JLabel guidanceTitle=label(t("PRÓXIMO PASSO","NEXT STEP"),13,true);
        message.setBorder(new EmptyBorder(0,0,0,0));
        JPanel guidanceText;
        if(console){
            guidanceText=new JPanel(new BorderLayout(0,1));
            guidanceText.setOpaque(false);
            guidanceText.add(guidanceTitle,BorderLayout.NORTH);
            message.setVerticalAlignment(SwingConstants.TOP);
            guidanceText.add(message,BorderLayout.CENTER);
        }else{
            guidanceText=stack();
            append(guidanceText,guidanceTitle,1);
            append(guidanceText,message,0);
        }
        JPanel guideContents=new JPanel(new BorderLayout(8,0));guideContents.setOpaque(false);guideContents.add(guidanceIcon,BorderLayout.WEST);guideContents.add(guidanceText,BorderLayout.CENTER);
        guidanceBody.add(guideContents,BorderLayout.CENTER);guidanceCard.add(guidanceStripe,BorderLayout.WEST);guidanceCard.add(guidanceBody,BorderLayout.CENTER);
        if(console){
            this.guidanceStripe=guidanceStripe;this.guidanceBody=guidanceBody;
            this.guidanceIcon=guidanceIcon;this.guidanceText=guidanceText;
            guidanceText.addComponentListener(new ComponentAdapter(){
                @Override public void componentResized(ComponentEvent event){
                    if(SpermPanel.this.guidanceText==guidanceText)fitGuideMessage();
                }
            });
        }
        return guidanceCard;
    }
    void toggleLanguage(){
        UiText.english=!UiText.english;Prefs.set("asma.sperm.english",UiText.english);render();
    }
    private static final class ConsoleBody extends JPanel implements Scrollable{
        ConsoleBody(){super(new BorderLayout());}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle visible,int orientation,int direction){return 18;}
        public int getScrollableBlockIncrement(Rectangle visible,int orientation,int direction){return Math.max(18,visible.height-18);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    void render(){
        String previousDrawer=drawerKind;closeDrawer();
        boolean shared=app.sameScale==null||app.sameScale.isSelected();
        JPanel outer=new JPanel(new BorderLayout(0,2));outer.setBackground(color(0));outer.setBorder(new EmptyBorder(3,5,1,5));
        if(app.frame!=null)app.frame.setTitle("SpermTraceJ"+(RELEASE.isEmpty()?"":"  ·  "+RELEASE));
        JPanel top=stack();
        JPanel brand=new JPanel(new BorderLayout(5,0));brand.setName("brand-header-row");brand.setOpaque(false);
        JPanel identity=stack();JLabel mark=brandMark();append(identity,mark,0);
        app.position=secondaryLabel("",12,false);app.position.setHorizontalAlignment(SwingConstants.LEFT);app.position.setName("image-position");
        app.position.setAlignmentX(Component.LEFT_ALIGNMENT);
        app.position.addComponentListener(new java.awt.event.ComponentAdapter(){
            public void componentResized(java.awt.event.ComponentEvent e){app.updatePosition();}
        });
        JLabel release=releaseLabel();
        release.setVerticalAlignment(SwingConstants.TOP);
        brand.add(identity,BorderLayout.CENTER);brand.add(release,BorderLayout.EAST);
        final int needed=mark.getPreferredSize().width+release.getPreferredSize().width+12;
        brand.addComponentListener(new java.awt.event.ComponentAdapter(){
            public void componentResized(java.awt.event.ComponentEvent event){
                boolean stack=brand.getWidth()<needed;
                BorderLayout layout=(BorderLayout)brand.getLayout();
                if(stack!=(layout.getLayoutComponent(BorderLayout.SOUTH)!=null)){
                    brand.remove(release);brand.add(release,stack?BorderLayout.SOUTH:BorderLayout.EAST);
                    brand.setMaximumSize(new Dimension(Integer.MAX_VALUE,brand.getPreferredSize().height));top.invalidate();outer.invalidate();brand.revalidate();
                }
            }
        });
        append(top,brand,1);top.add(app.position);app.updatePosition();outer.add(top,BorderLayout.NORTH);

        content=stack();
        JPanel project=accordion(0,"Projeto","Project","lucide/microscope");
        JPanel files=row(5), output=row(5);
        files.add(icon("image-open","Abrir imagem","Open image","lucide/image-plus",()->app.openSelectedImages()));
        files.add(icon("folder","Abrir pasta","Open folder","lucide/folder-open",app::openFolder));
        files.add(icon("project-new","Criar novo projeto","Create new project","lucide/file-plus",app::createNewProject));
        files.add(icon("project-open","Abrir projeto","Open project","lucide/file-input",()->app.openProject()));
        files.add(icon("project-save","Salvar projeto (Ctrl+S)","Save project (Ctrl+S)","lucide/save",()->app.saveProjectAsync()));
        append(project,files,2);
        output.add(icon("project-save-as","Salvar como...","Save as...","lucide/save-all",()->app.saveProjectAsAsync()));
        output.add(icon("project-copy","Salvar cópia...","Save a copy...","lucide/copy",()->app.saveProjectCopyAsync()));
        output.add(icon("excel","Exportar Excel","Export Excel","lucide/file-spreadsheet",()->app.saveBatch()));
        JButton speciesIcon=icon("species","Espécie e coloração do projeto","Project species and stain","lucide/git-fork",()->app.editProjectSpecies());output.add(speciesIcon);JButton reports=icon("reports","Relatórios morfométricos","Morphometric reports","lucide/clipboard-list",()->new ReportsWindow(this).open());reports.getAccessibleContext().setAccessibleName(t("Relatórios","Reports"));output.add(reports);append(project,output,2);

        JPanel imageBody=accordion(1,"Imagem","Image","lucide/image");
        JPanel columns=new JPanel(new GridLayout(1,2,6,0));columns.setOpaque(false);JPanel visual=stack(),navigation=stack();
        append(visual,label(t("Visualização","View"),11,true),1);append(navigation,label(t("Navegação","Navigation"),11,true),1);
        JPanel views=new JPanel(new GridLayout(1,5,5,0));views.setOpaque(false);
        views.add(icon("zoom-in","Ampliar zoom","Zoom in","lucide/zoom-in",()->app.workspace.zoom(1.41421356)));
        views.add(icon("zoom-out","Reduzir zoom","Zoom out","lucide/zoom-out",()->app.workspace.zoom(.70710678)));
        views.add(icon("fit","Enquadrar","Fit image","lucide/focus",()->app.workspace.fitImage()));
        views.add(icon("expand","Expandir","Expand","lucide/maximize-2",()->app.workspace.toggleExpanded()));
        pointerButton=icon("pointer-mode","Selecionar célula","Select cell","lucide/mouse-pointer",()->app.togglePointer());views.add(pointerButton);
        append(visual,views,1);
        zoomLabel=label(t("Pixel size: —","Pixel size: —"),11,false);zoomLabel.setName("current-pixel-size");zoomLabel.getAccessibleContext().setAccessibleName(t("Zoom e pixel size da imagem ativa","Active image zoom and pixel size"));zoomLabel.setToolTipText(t("Pixel size em µm por pixel quando a escala estiver confirmada.","Pixel size in µm per pixel when the scale is confirmed."));zoomLabel.setHorizontalAlignment(SwingConstants.CENTER);append(visual,zoomLabel,1);
        JPanel arrows=new JPanel(new GridLayout(3,3,1,1));arrows.setOpaque(false);
        arrows.add(Box.createGlue());arrows.add(icon("pan-up","Mover para cima","Pan up","lucide/chevron-up",()->app.workspace.pan(0,-1)));arrows.add(Box.createGlue());
        arrows.add(icon("pan-left","Mover para a esquerda","Pan left","lucide/chevron-left",()->app.workspace.pan(-1,0)));
        arrows.add(icon("center","Centralizar na cabeça","Center on head","lucide/crosshair",()->app.workspace.center()));
        arrows.add(icon("pan-right","Mover para a direita","Pan right","lucide/chevron-right",()->app.workspace.pan(1,0)));
        arrows.add(Box.createGlue());arrows.add(icon("pan-down","Mover para baixo","Pan down","lucide/chevron-down",()->app.workspace.pan(0,1)));arrows.add(Box.createGlue());
        for(Component c:arrows.getComponents())if(c instanceof JButton)c.setPreferredSize(new Dimension(26,21));
        JPanel pan=new JPanel(new FlowLayout(FlowLayout.CENTER,0,0));pan.setOpaque(false);pan.add(arrows);append(navigation,pan,0);
        columns.add(visual);columns.add(navigation);append(imageBody,columns,1);
        JButton batch=action("gallery",t("Lote","Batch"),"lucide/images",false,()->BatchGallery.open(app));batch.setToolTipText(t("Miniaturas do lote","Batch thumbnails"));
        JButton colorButton=action("color-drawer",t("Cor","Color"),"lucide/sliders-horizontal",false,()->toggleDrawer("color"));colorButton.setToolTipText(t("Ajustes de cor","Color adjustments"));
        batch.setPreferredSize(new Dimension(120,32));colorButton.setPreferredSize(new Dimension(120,32));pair(imageBody,batch,colorButton,2);
        app.sameScale=new JCheckBox(t("Mesma escala no lote","Shared batch scale"),shared);app.sameScale.setName("sameScale");app.sameScale.setSelectedIcon(new PanelIcon("lucide/square-check"));app.sameScale.setFont(font(12,false));app.sameScale.setOpaque(false);app.sameScale.setForeground(color(2));app.sameScale.setHorizontalAlignment(SwingConstants.LEFT);
        app.sameScale.setToolTipText(t("Confirmo o mesmo aumento e resolução das imagens.","I confirm that the images have the same magnification and resolution."));app.sameScale.addActionListener(e->app.sameScaleChanged());
        JPanel scaleRow=new JPanel(new GridLayout(1,1));scaleRow.setName("same-scale-click-target");scaleRow.setOpaque(false);scaleRow.add(app.sameScale);append(imageBody,scaleRow,1);

        JPanel measure=accordion(2,"Medidas","Measurements","lucide/vector-square");
        newHeadButton=action("new",t("Nova cabeça","New head"),"lucide/circle-plus",false,()->{if(app.drawHeadMode)app.cancelManualDraft();else app.newHead();});
        drawHeadButton=action("draw-head",t("Desenhar cabeça","Draw head"),"lucide/pencil",false,()->{if(app.drawHeadMode)app.restartManualDraft();else app.startDrawHead();});
        newHeadButton.setFont(font(14,true));drawHeadButton.setFont(font(14,true));newHeadButton.setPreferredSize(new Dimension(120,32));drawHeadButton.setPreferredSize(new Dimension(140,32));pair(measure,newHeadButton,drawHeadButton,4);
        JPanel editingCard=new JPanel(new BorderLayout(0,5));editingCard.setName("selected-head-editing-card");editingCard.setOpaque(true);editingCard.setBackground(palette==0?color(0):token("panel"));
        editingCard.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(token("border")),new EmptyBorder(4,5,5,5)));
        JLabel editingLabel=label(t("Edição da cabeça selecionada","Selected head editing"),12,true);editingCard.add(editingLabel,BorderLayout.NORTH);
        JPanel editors=new JPanel(new GridLayout(1,3,12,0));editors.setOpaque(false);editors.setName("head-editing-controls");
        editOutlineButton=editorAction("edit", "Contorno","Outline","lucide/squircle-dashed",()->app.edit());
        editLengthButton=editorAction("axis","Comprimento","Length","lucide/move-vertical",()->app.adjustAxis());
        editWidthButton=editorAction("width","Largura","Width","lucide/move-horizontal",()->app.startLine(true));
        editors.add(editOutlineButton);editors.add(editLengthButton);editors.add(editWidthButton);
        JPanel editingContents=stack();append(editingContents,editors,4);
        acceptButton=action("accept",t("Aceitar edição","Accept edit"),"lucide/check",true,()->app.accept());acceptButton.setFont(font(15,true));acceptButton.setIconTextGap(10);acceptButton.setBorder(new EmptyBorder(5,12,5,12));acceptButton.setPreferredSize(new Dimension(150,36));append(editingContents,acceptButton,0);
        editingCard.add(editingContents,BorderLayout.CENTER);append(measure,editingCard,2);
        JButton reviewButton=action("review-drawer",t("Revisão de células","Cell review"),"lucide/list-checks",false,()->toggleDrawer("review"));reviewButton.setFont(font(14,true));reviewButton.setPreferredSize(new Dimension(140,32));append(measure,reviewButton,4);
        JPanel utilities=new JPanel(new GridLayout(1,6,8,0));utilities.setOpaque(false);
        utilities.add(icon("lines","Ver linhas","Show lines","lucide/vector-polygon",()->app.viewLines()));
        cellVisibilityButton=icon("cells",cellVisibilityLabel(),cellVisibilityLabel(),app.showCells?"lucide/eye-off":"lucide/eye",()->{
            app.showCells=!app.showCells;app.updateCellOverlay();String hint=cellVisibilityLabel();cellVisibilityButton.setSelected(app.showCells);
            cellVisibilityButton.setIcon(new PanelIcon(app.showCells?"lucide/eye-off":"lucide/eye"));cellVisibilityButton.setToolTipText(hint);cellVisibilityButton.getAccessibleContext().setAccessibleName(hint);
        });cellVisibilityButton.setSelected(app.showCells);utilities.add(cellVisibilityButton);
        calibrateButton=icon("scale","Calibrar barra","Calibrate bar","lucide/ruler-dimension-line",()->app.startCalibration());utilities.add(calibrateButton);
        utilities.add(icon("pixel-size","Definir pixel size manualmente","Set pixel size manually","lucide/pencil-ruler",()->app.setPixelSizeManually()));
        utilities.add(icon("roi","Salvar ROIs","Save ROIs","lucide/download",()->app.save()));
        rejectButton=icon("reject","Descartar cabeça (Delete / Backspace / Esc)","Discard head (Delete / Backspace / Esc)","lucide/trash",()->app.reject());
        utilities.add(rejectButton);
        for(Component c:utilities.getComponents())if(c instanceof JButton)c.setPreferredSize(new Dimension(32,28));append(measure,utilities,2);
        JPanel selectedRow=new JPanel(new BorderLayout(5,0));selectedRow.setOpaque(false);selectedRow.add(label(t("Cabeça selecionada","Selected head"),11,true),BorderLayout.WEST);
        app.list=new JComboBox<String>();app.list.setFont(font(13,false));app.list.setBackground(color(1));app.list.setForeground(color(2));
        app.list.setUI(new javax.swing.plaf.basic.BasicComboBoxUI(){protected JButton createArrowButton(){JButton b=new JButton(new PanelIcon("lucide/chevron-down"));b.setBackground(color(1));b.setForeground(color(2));b.setBorder(new EmptyBorder(0,3,0,3));return b;}});
        app.list.setPreferredSize(new Dimension(180,26+fontDelta));app.list.addActionListener(e->{if(!app.updating)app.chooseEntry();});selectedRow.add(app.list,BorderLayout.CENTER);append(measure,selectedRow,1);

        JPanel viewport=new ConsoleBody();viewport.setBackground(color(0));viewport.setOpaque(true);viewport.setBorder(new EmptyBorder(0,0,8,0));viewport.add(content,BorderLayout.NORTH);
        JScrollPane scroll=new JScrollPane(viewport,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getViewport().setBackground(color(0));scroll.setBackground(color(0));scroll.setName("console-body-scroll");scroll.setBorder(null);scroll.setMinimumSize(new Dimension(0,0));
        scroll.getVerticalScrollBar().setUnitIncrement(18);outer.add(scroll,BorderLayout.CENTER);

        JPanel bottom=stack();app.message=label(t("Abra uma pasta ou crie um projeto para começar.","Open a folder or create a project to begin."),13,true);
        guidanceCard=guidance(app.message,true);append(bottom,guidanceCard,2);
        guidanceCard.setMinimumSize(new Dimension(0,46));
        JButton undo=action("undo",t("Desfazer","Undo"),"lucide/rotate-ccw",false,()->app.history.undo());
        JButton redo=action("redo",t("Refazer","Redo"),"lucide/rotate-cw",false,()->app.history.redo());undo.setToolTipText(undo.getText()+" (Ctrl+Z)");redo.setToolTipText(redo.getText()+" (Ctrl+Y)");
        for(JButton b:new JButton[]{undo,redo}){b.setFont(font(14,true));b.setIconTextGap(9);b.setBorder(new EmptyBorder(5,10,5,10));b.setPreferredSize(new Dimension(150,36));}pair(bottom,undo,redo,3);
        JButton previousImage=action("prev",t("Imagem anterior","Previous image"),"lucide/step-back",false,()->app.switchJob(app.jobIndex-1));
        JButton nextImage=action("next",t("Próxima imagem","Next image"),"lucide/step-forward",false,()->app.nextImage());
        for(JButton b:new JButton[]{previousImage,nextImage}){b.setFont(font(13,true));b.setIconTextGap(6);b.setBorder(new EmptyBorder(5,6,5,6));b.setPreferredSize(new Dimension(150,42));}
        nextImage.setHorizontalTextPosition(SwingConstants.LEADING);
        pair(bottom,previousImage,nextImage,5);
        JPanel footer=new JPanel(new BorderLayout(4,0));footer.setOpaque(false);
        JButton language=action("language",t("English","Português (BR)"),null,false,this::toggleLanguage);
        language.setFont(font(10,false));language.setPreferredSize(new Dimension(122,23));language.setMinimumSize(new Dimension(122,23));language.setToolTipText(t("Mudar idioma para inglês","Switch to Brazilian Portuguese"));footer.add(language,BorderLayout.WEST);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,1,0));controls.setOpaque(false);
        appearanceButton=icon("appearance-drawer","Aparência","Appearance","lucide/palette",()->toggleAppearance());appearanceButton.setName("appearance-drawer");
        JButton debug=icon("debug","Debug","Debug","lucide/bug",()->toggleDebug());
        JButton about=icon("about","Informações","Info","lucide/info",()->AboutDialog.show(this,app.frame,false));
        for(JButton b:new JButton[]{appearanceButton,debug,about}){b.setPreferredSize(new Dimension(25,23));b.setMinimumSize(new Dimension(25,23));b.setBorder(new EmptyBorder(0,0,0,0));controls.add(b);}footer.add(footerControls(controls,GridBagConstraints.EAST),BorderLayout.EAST);
        append(bottom,footer,0);outer.add(bottom,BorderLayout.SOUTH);
        root=outer;
        if(app.frame!=null){app.frame.setContentPane(outer);app.frame.validate();app.frame.repaint();}
        app.refresh();app.updatePosition();refreshPixelSize();if(app.workspace!=null)updateZoom();updateGuide(null);
        if(previousDrawer!=null&&app.frame!=null&&app.frame.isShowing())openDrawer(previousDrawer);
    }
    private Color nextStepIconColor(){return night?Color.decode("#EDF1F4"):Color.decode("#34424C");}
    void setCalibrationActive(boolean active){if(calibrateButton!=null){calibrateButton.setSelected(active);calibrateButton.putClientProperty("available",active);calibrateButton.repaint();}}
    void updateGuide(String event){updateGuide(event,false);}
    void updateGuide(String event,boolean detection){
        if(app.message==null)return;String body=null;String lower=event==null?"":event.toLowerCase(java.util.Locale.ROOT);
        boolean saved=event!=null && (event.startsWith(UiText.get("Projeto salvo: ")) || event.startsWith(UiText.get("Cópia salva: "))) || lower.contains("salvo em")||lower.contains("projeto salvo")||lower.contains("cópia salva")||UiText.get("Salvando projeto… aguarde.").equals(event)||lower.contains("salvamento automático")||lower.contains("autosave");
        boolean error=event!=null && (event.startsWith(UiText.get("Falha ao salvar o projeto: ")) || event.equals(UiText.get("O salvamento automático falhou. Salve o projeto manualmente."))) || lower.startsWith("sem proposta:")||lower.startsWith("não foi possível")||lower.startsWith("falha")||lower.startsWith("erro")||lower.contains("inválid")||lower.contains("inválido")||lower.contains("salvamento automático falhou")||lower.contains("automatic recovery save failed");
        boolean endOfQueue=app.batchFinished||lower.startsWith("fim da fila")||lower.startsWith("end of queue");
        if(detection||saved||error||lower.startsWith("auto lote")||lower.startsWith("auto batch"))body=event.replace("\n","<br>");
        else if(endOfQueue)body=UiText.get("Fim da fila. Clique Salvar Excel do lote para exportar.");
        else if(app.calStep==1)body=t("Clique em uma extremidade da barra de escala.","Click one end of the scale bar.");
        else if(app.calStep==2)body=UiText.get("Agora clique na outra extremidade da MESMA barra.");
        else if(app.drawHeadMode)body=app.manualHint();
        else if(app.axisEditing)body=app.lineHint();
        else body=app.reviewOrDetectionHint();
        if(body==null){
            if(app.selected!=null&& !"DESCARTADO".equals(app.selected.status))body=t("Revise contorno, comprimento e largura; depois aceite.","Review outline, length and width, then accept.");
            else if(app.projectFile!=null||!app.jobs.isEmpty()||app.active!=null)body=t("Selecione uma imagem e delimite uma nova cabeça.","Select an image and outline a new head.");
            else body=t("Use Abrir pasta para incluir imagens.","Use Open folder to add images.");
        }
        if(guidanceStripe!=null)guidanceStripe.setBackground(error?token("accentDark"):token("instructionStripe"));
        if(guidanceIcon!=null){guidanceIcon.setForeground(saved||error?color(2):nextStepIconColor());guidanceIcon.setIcon(new PanelIcon(saved?"lucide/save-check":error?"lucide/triangle-exclamation-point":"lucide/circle-arrow-right"));}
        setGuideMessage(body);
        refreshStates();
    }
    void refreshPixelSize(){updateZoom();}
    private void setGuideMessage(String body){
        guideMessage=body;
        fitGuideMessage();
    }
    private void fitGuideMessage(){
        if(app.message==null||guideMessage==null)return;
        int width=guidanceText==null?0:guidanceText.getWidth();
        String body=width>0?"<body width='"+width+"'>":"<body>";
        String text="<html>"+body+guideMessage+"</body></html>";
        if(!text.equals(app.message.getText()))app.message.setText(text);
        if(guidanceCard==null)return;
        int height=Math.max(46,guidanceBody.getPreferredSize().height+5);
        if(guidanceCard.getPreferredSize().height!=height){
            guidanceCard.setPreferredSize(new Dimension(1,height));
            guidanceCard.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
            guidanceCard.revalidate();
        }
        guidanceCard.repaint();
    }
    void reportError(String text){
        if(app.message==null)return;
        if(guidanceStripe!=null)guidanceStripe.setBackground(token("accentDark"));
        if(guidanceIcon!=null){
            guidanceIcon.setForeground(color(2));
            guidanceIcon.setIcon(new PanelIcon("lucide/triangle-exclamation-point"));
        }
        setGuideMessage(t("Erro: ","Error: ")+(text==null?t("verifique o diagnóstico.","check the diagnostics."):text));
    }
    void refreshStates(){
        boolean drawing=app.drawHeadMode;
        if(newHeadButton!=null)((SoftButton)newHeadButton).drawingAction(
            drawing?t("Cancelar desenho","Cancel drawing"):t("Nova cabeça","New head"),
            drawing?"lucide/circle-x":"lucide/circle-plus",drawing?" (Esc)":"");
        if(drawHeadButton!=null)((SoftButton)drawHeadButton).drawingAction(
            drawing?t("Reiniciar desenho","Restart drawing"):t("Desenhar cabeça","Draw head"),
            drawing?"lucide/rotate-ccw":"lucide/pencil","");
        if(acceptButton!=null)((SoftButton)acceptButton).drawingAction(
            drawing?t("Verificar desenho","Check drawing"):t("Aceitar edição","Accept edit"),
            drawing?"lucide/list-check":"lucide/check"," (Enter)");
        if(rejectButton!=null)rejectButton.setEnabled(!drawing);
        if(app.list!=null)app.list.setEnabled(!drawing);
        boolean selected=app.active!=null&&app.selected!=null&& !"DESCARTADO".equals(app.selected.status);boolean pending=selected&&"PENDENTE".equals(app.selected.status);
        for(JButton b:new JButton[]{editOutlineButton,editLengthButton,editWidthButton})if(b!=null){b.setEnabled(selected);b.putClientProperty("available",selected);}
        if(acceptButton!=null){
            boolean checkDraft=app.manualDraft!=null&&app.manualDraft.canFinish();
            acceptButton.setEnabled(pending||checkDraft);
            acceptButton.putClientProperty("available",pending||checkDraft);
        }
        if(editOutlineButton!=null)editOutlineButton.setSelected(app.contourEditing);
        if(editLengthButton!=null)editLengthButton.setSelected(app.axisEditing&&!app.widthEditing);
        if(editWidthButton!=null)editWidthButton.setSelected(app.axisEditing&&app.widthEditing);
        if(acceptButton!=null)acceptButton.setSelected(pending);
        if(newHeadButton!=null)newHeadButton.putClientProperty("featured",!app.pending());
        if(drawHeadButton!=null)drawHeadButton.setSelected(app.drawHeadMode);
        if(pointerButton!=null)pointerButton.setSelected(app.pointerMode);
        for(JButton b:new JButton[]{editOutlineButton,editLengthButton,editWidthButton,acceptButton,newHeadButton,drawHeadButton,pointerButton})if(b!=null)b.repaint();
    }
    void toggleDebug(){
        if(debugDialog!=null&&debugDialog.isShowing()){debugDialog.dispose();debugDialog=null;debugArea=null;return;}
        app.debug("Painel de diagnóstico aberto");debugDialog=new JDialog(app.frame,t("Diagnóstico SpermTraceJ","SpermTraceJ diagnostics"),false);PluginWindowIcon.apply(debugDialog);
        JPanel shell=new JPanel(new BorderLayout(8,8));shell.setBackground(color(0));shell.setBorder(new EmptyBorder(12,12,12,12));
        shell.add(label(t("Diagnóstico técnico","Technical diagnostics"),18,true),BorderLayout.NORTH);
        debugArea=new JTextArea(app.debugReport(),18,48);debugArea.setEditable(false);debugArea.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));debugArea.setLineWrap(false);debugArea.setCaretPosition(debugArea.getDocument().getLength());
        JScrollPane scroll=new JScrollPane(debugArea);shell.add(scroll,BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));actions.setOpaque(false);
        JButton update=action("debug-update",t("Atualizar","Refresh"),"lucide/rotate-cw",false,()->refreshDebug());
        JButton copy=action("debug-copy",t("Copiar diagnóstico","Copy diagnostics"),"lucide/copy",false,()->{
            refreshDebug();Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(debugArea.getText()),null);app.debug("Diagnóstico copiado para a área de transferência");
        });
        JButton close=action("debug-close",t("Fechar","Close"),"lucide/circle-x",false,()->{debugDialog.dispose();debugDialog=null;debugArea=null;});
        actions.add(update);actions.add(copy);actions.add(close);shell.add(actions,BorderLayout.SOUTH);
        debugDialog.setContentPane(shell);debugDialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);debugDialog.setSize(620,430);debugDialog.setLocationRelativeTo(app.frame);debugDialog.setVisible(true);
    }
    void changeFont(int direction){
        fontDelta=Math.max(-2,Math.min(4,fontDelta+direction));
        Prefs.set("asma.sperm.fontDelta",(double)fontDelta);render();
    }
    void updateZoom(){
        if(zoomLabel==null)return;
        ImagePlus im=app.active;
        if(im==null&&app.workspace!=null)im=app.workspace.photo();
        if(app.workspace!=null)updateColorValues(app.workspace.photo());
        String zoom="";if(im!=null&&im.getWindow()!=null)zoom=Math.round(im.getWindow().getCanvas().getMagnification()*100)+"%";
        ReportCalibration.Decision resolved=im==null?null:app.calibrationFor(im);
        String scale=resolved==null?"µm/px: —":resolved.valid()?ij.IJ.d2s(resolved.scale,7)+" µm/px":
                resolved.origin==ReportCalibration.CONFLICT?t("Calibração em conflito","Calibration conflict"):t("µm/px: não confirmado","µm/px: unconfirmed");
        zoomLabel.setToolTipText(resolved==null?null:resolved.detail());
        String value=zoom.isEmpty()?scale:zoom+"  ·  "+scale;
        if(!zoomLabel.getText().equals(value))zoomLabel.setText(value);
    }
    JPanel compactBar(){
        JPanel p=row(7);p.setOpaque(true);p.setBackground(color(0));
        p.add(icon("return","Voltar ao painel","Return to panel","lucide/panel-right-open",()->app.workspace.toggleExpanded()));
        p.add(icon("less","Reduzir zoom","Zoom out","lucide/zoom-out",()->app.workspace.zoom(.70710678)));
        p.add(icon("more","Ampliar zoom","Zoom in","lucide/zoom-in",()->app.workspace.zoom(1.41421356)));
        p.add(icon("left","Esquerda","Left","lucide/chevron-left",()->app.workspace.pan(-1,0)));
        p.add(icon("up","Cima","Up","lucide/chevron-up",()->app.workspace.pan(0,-1)));
        p.add(icon("down","Baixo","Down","lucide/chevron-down",()->app.workspace.pan(0,1)));
        p.add(icon("right","Direita","Right","lucide/chevron-right",()->app.workspace.pan(1,0)));return p;
    }
}
