package spermtracej.v088test;

import java.awt.*;
import java.util.Properties;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

final class MorphologyWindow {
    final SpermPanel theme;
    final SpeciesSettings project;
    final Properties catalog;
    final String prefix;
    final JPanel root=new JPanel(new BorderLayout(0,6));
    JDialog dialog;
    JScrollPane scroll;
    int shape;
    boolean filiform,featuresOpen,structuresOpen,saved;
    final boolean[] flags=new boolean[9];
    boolean alternative,profileDraft;
    // Stable morphology IDs, separate from all numeric detector values.
    String descriptor(){
        StringBuilder bits=new StringBuilder(ids[shape]).append(':').append(filiform?'1':'0').append(alternative?'1':'0');
        for(boolean flag:flags)bits.append(flag?'1':'0');
        return bits.toString();
    }
    static boolean valid(String value){
        if(value==null||!value.matches("[a-z]+:[01]{11}"))return false;
        String name=value.substring(0,value.indexOf(':'));
        return java.util.Arrays.asList(ids).contains(name)&&(value.charAt(value.indexOf(':')+1)=='0'||name.equals("alongada"));
    }
    void restore(String value){
        if(!valid(value))throw new IllegalArgumentException(tr("Morfotipo inválido|Invalid morphology"));
        int split=value.indexOf(':');shape=java.util.Arrays.asList(ids).indexOf(value.substring(0,split));
        filiform=value.charAt(split+1)=='1';alternative=value.charAt(split+2)=='1';
        for(int i=0;i<flags.length;i++)flags[i]=value.charAt(split+3+i)=='1';
    }
    String shapeLabel(){return filiform?tr("Filiforme|Filiform"):tr(shapes[shape]);}
    HeadGeometry strategy(){return HeadGeometry.select(ids[shape],filiform,alternative);}
    Icon shapeIcon(){return art(filiform?"cabeca-filiforme":shape==5?null:"cabeca-"+ids[shape]).getIcon();}
    static final String[] shapes={"Arredondada|Round","Ovalada / elíptica|Oval / elliptical","Alongada|Elongated","Falciforme|Falciform","Complexa|Complex","Não determinada|Undetermined"};
    static final String[] descriptions={"Contorno aproximadamente circular.|Approximately circular outline.","Comprimento maior que a largura.|Length exceeds width.","Cabeça comprida, com largura perceptível.|Long head with discernible width.","Geometria curva, em forma de foice.|Curved, sickle-shaped outline.","Forma especializada.|Specialized head shape.","Sem forma de referência definida.|No reference shape specified."};
    static final String[] ids={"arredondada","ovalada","alongada","falciforme","complexa","indeterminada"};
    static final String[] features={"Curvada|Curved","Simétrica|Symmetrical","Assimétrica|Asymmetrical","Afilada|Tapered","Convexidade / concavidade|Convexity / concavity","Irregularidades do contorno|Outline irregularities","Gancho apical|Apical hook","Projeção apical|Apical projection","Arquitetura helicoidal|Helical architecture"};
    static final String[] structures={"estrutura-gancho-apical","estrutura-projecao-apical","estrutura-helicoidal"};
    MorphologyWindow(SpermPanel theme,SpeciesSettings project,Properties catalog,String prefix){
        this.theme=theme;this.project=project;this.catalog=catalog;this.prefix=prefix;
        root.addComponentListener(new java.awt.event.ComponentAdapter(){int columns;
            public void componentResized(java.awt.event.ComponentEvent e){int n=columnsAt(root.getWidth());if(n!=columns){columns=n;if(dialog!=null)render();}}});
        String legacy=catalog.getProperty(prefix.substring(0,prefix.length()-5)+"morphotypes",project.species.equals(SpeciesSettings.REFERENCE_SPECIES)?"Oval ou elíptica":"");
        shape=legacyShape(legacy);
        for(int i=0;i<ids.length;i++)if(ids[i].equals(catalog.getProperty(prefix+"shape")))shape=i;
        filiform=shape==2&&Boolean.parseBoolean(catalog.getProperty(prefix+"filiform",String.valueOf(legacy.contains("Filiforme"))));
        for(int i=0;i<flags.length;i++)flags[i]=Boolean.parseBoolean(catalog.getProperty(prefix+"feature."+i,String.valueOf(i==6&&legacy.contains("gancho")||i==8&&legacy.contains("Helicoidal"))));
        alternative=Boolean.parseBoolean(catalog.getProperty(prefix+"alternative","false"));
    }
    static int legacyShape(String legacy){return legacy.contains("Filiforme")||legacy.contains("Alongada")?2:legacy.contains("Oval")?1:legacy.contains("Falciforme")?3:legacy.contains("complexa")?4:5;}
    int columnsAt(int w){return w>730+theme.currentFontDelta()*24?3:w>560?2:1;}
    String tr(String pair){return pair.split("[|]")[UiText.english?1:0];}
    JPanel panel(LayoutManager layout){JPanel p=new JPanel(layout);p.setBackground(theme.color(0));return p;}
    JPanel column(){JPanel p=panel(null);p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));return p;}
    void addRow(JPanel p,JComponent child){child.setAlignmentX(0);child.setMaximumSize(new Dimension(Integer.MAX_VALUE,child.getPreferredSize().height));p.add(child);}
    JPanel card(LayoutManager layout,Color fill,Color edge,int padding){
        JPanel card=new JPanel(layout){
            protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(fill);g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);
                g.setColor(edge);g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);g.dispose();
            }
        };
        card.setOpaque(false);card.setBorder(new EmptyBorder(padding,padding,padding,padding));return card;
    }
    JLabel art(String id){
        JLabel label=new JLabel();if(id==null)return label;
        String base="/head/"+(theme.isNightMode()?"dark":"light")+"/"+id;
        for(String suffix:new String[]{".svg","_48px.png"}){
            java.net.URL url=getClass().getResource(base+suffix);if(url==null)continue;
            try{java.awt.image.BufferedImage img=javax.imageio.ImageIO.read(url);
                if(img!=null){int w=img.getWidth(),h=img.getHeight();double scale=40.0/Math.max(w,h);
                    label.setIcon(new ImageIcon(img.getScaledInstance((int)Math.round(w*scale),(int)Math.round(h*scale),Image.SCALE_SMOOTH)));return label;}
            }catch(java.io.IOException ignored){}
        }
        ij.IJ.log("SpermTraceJ: missing morphology illustration "+id);label.setPreferredSize(new Dimension(40,40));label.setBorder(BorderFactory.createDashedBorder(theme.token("border")));return label;
    }
    void forwardClick(Component c,AbstractButton target){
        if(c==target)return;
        c.addMouseListener(new java.awt.event.MouseAdapter(){public void mouseClicked(java.awt.event.MouseEvent e){if(target.isEnabled())target.doClick();}});
        if(c instanceof Container)for(Component child:((Container)c).getComponents())forwardClick(child,target);
    }
    JButton section(String name,boolean open,Runnable toggle){
        JButton button=new JButton(name){
            protected void paintComponent(Graphics graphics){
                Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(theme.token(open?"instruction":"panel"));g.fillRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);
                g.setColor(theme.token("border"));g.drawRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);
                int x=getWidth()-22,y=getHeight()/2;g.setColor(theme.color(2));g.setStroke(new BasicStroke(2));
                if(open)g.drawPolyline(new int[]{x-4,x,x+4},new int[]{y+2,y-2,y+2},3);
                else g.drawPolyline(new int[]{x-2,x+2,x-2},new int[]{y-4,y,y+4},3);g.dispose();super.paintComponent(graphics);
            }};
        style(button);button.setContentAreaFilled(false);button.setBorder(new EmptyBorder(9,12,9,30));button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFont(theme.font(14,true));button.addActionListener(e->toggle.run());return button;
    }
    String reference(){return catalog.getProperty(prefix.substring(0,prefix.length()-5)+"morphotypes",project.species.equals(SpeciesSettings.REFERENCE_SPECIES)?"Oval ou elíptica":"");}
    void restoreReference(){
        Properties defaults=new Properties();defaults.setProperty(prefix.substring(0,prefix.length()-5)+"morphotypes",reference());
        MorphologyWindow ref=new MorphologyWindow(theme,project,defaults,prefix);shape=ref.shape;filiform=ref.filiform;alternative=false;System.arraycopy(ref.flags,0,flags,0,flags.length);render();
    }
    String selectedNames(int start,int end){
        java.util.List<String> names=new java.util.ArrayList<>();for(int i=start;i<end;i++)if(flags[i])names.add(tr(features[i]));

        return names.size()>2?names.get(0)+", "+names.get(1)+" +"+(names.size()-2):String.join(", ",names);
    }
    void style(AbstractButton button){button.setOpaque(false);button.setForeground(theme.color(2));button.setFont(theme.font(13,false));}
    JButton action(String label,Runnable callback){return theme.action("head-"+label,label,null,false,()->callback.run());}
    void row(JPanel list,int index,boolean sub){
        boolean selected=sub?filiform:shape==index;
        Color fill=theme.token(selected?"instruction":"panel");
        JPanel row=card(new BorderLayout(10,0),fill,selected?theme.token("accentDark"):fill,4);
        row.setBorder(new EmptyBorder(4,sub?30:8,4,8));
        JPanel lead=panel(new FlowLayout(FlowLayout.LEFT,3,0));lead.setOpaque(false);
        AbstractButton pick=sub?new JCheckBox():new JRadioButton();style(pick);pick.setSelected(selected);pick.setEnabled(!sub||shape==2);
        String name=sub?tr("Filiforme|Filiform"):tr(shapes[index]);
        pick.getAccessibleContext().setAccessibleName(name);
        pick.addActionListener(e->{alternative=false;shape=index;filiform=sub&&pick.isSelected();render();});
        lead.add(pick);lead.add(art(sub?"cabeca-filiforme":index==5?null:"cabeca-"+ids[index]));
        row.add(lead,BorderLayout.WEST);
        JPanel words=column();words.setOpaque(false);
        addRow(words,theme.label(name,14,true));addRow(words,theme.secondaryLabel("<html>"+(sub?tr("Subtipo da alongada, muito estreita e comprida.|Very narrow, long subtype of elongated."):tr(descriptions[index]))+"</html>",12,false));
        row.add(words);forwardClick(row,pick);addRow(list,row);
    }
    void flag(JPanel parent,int i){
        JCheckBox check=new JCheckBox(tr(features[i]),flags[i]);style(check);
        if(i>=6)check.setIconTextGap(5);
        check.addActionListener(e->{flags[i]=check.isSelected();if(i==1&&flags[i])flags[2]=false;if(i==2&&flags[i])flags[1]=false;render();});
        JPanel line=i>=6?card(new FlowLayout(FlowLayout.LEFT,2,0),theme.token("panel"),theme.token("border"),4):panel(new FlowLayout(FlowLayout.LEFT,3,0));if(i>=6)line.add(art(structures[i-6]));line.add(check);forwardClick(line,check);parent.add(line);
    }
    void render(){
        int y=scroll==null?0:scroll.getVerticalScrollBar().getValue();
        root.removeAll();root.setBackground(theme.color(0));root.setBorder(new EmptyBorder(15,15,15,15));
        JPanel header=column();String title=tr("Morfologia da cabeça espermática|Sperm head morphology");
        if(dialog!=null)dialog.setTitle(title);addRow(header,theme.label(title,21,true));header.add(Box.createVerticalStrut(5));addRow(header,theme.secondaryLabel(project.species+ " • " +CatalogLabels.display(7,project.stain,UiText.english),13,false));root.add(header,BorderLayout.NORTH);
        JPanel body=column();JPanel forms=card(null,theme.token("panel"),theme.token("border"),10);forms.setLayout(new BoxLayout(forms,BoxLayout.Y_AXIS));addRow(forms,theme.label(tr("Forma geral da cabeça|General head shape"),15,true));
        for(int i=0;i<shapes.length;i++){row(forms,i,false);if(i==2)row(forms,i,true);}addRow(body,forms);body.add(Box.createVerticalStrut(10));
        addRow(body,section(tr("Características complementares|Additional features"),featuresOpen,()->{featuresOpen=!featuresOpen;render();}));
        if(featuresOpen){JPanel grid=panel(new GridLayout(0,Math.min(2,columnsAt(root.getWidth())),4,1));for(int i=0;i<6;i++)flag(grid,i);addRow(body,grid);
        }
        body.add(Box.createVerticalStrut(10));addRow(body,section(tr("Estruturas especializadas|Specialized structures"),structuresOpen,()->{structuresOpen=!structuresOpen;render();}));
        if(structuresOpen){JPanel group=panel(new GridLayout(0,columnsAt(root.getWidth()),5,4));for(int i=6;i<9;i++)flag(group,i);addRow(body,group);}
        JPanel wrap=panel(new BorderLayout());wrap.add(body,BorderLayout.NORTH);scroll=new JScrollPane(wrap,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);scroll.setBorder(null);scroll.getVerticalScrollBar().setUnitIncrement(18);root.add(scroll);
        JPanel footer=column();JPanel foot=card(null,theme.token("instruction"),theme.token("border"),10);foot.setLayout(new BoxLayout(foot,BoxLayout.Y_AXIS));addRow(foot,theme.label(tr("Forma: |Shape: ")+tr(shapes[shape])+(filiform?" · "+tr("Filiforme|Filiform"):""),13,true));
        addRow(foot,theme.label(tr("Perfil: |Profile: ")+project.species+" + "+CatalogLabels.display(7,project.stain,UiText.english),12,false));
        HeadGeometry strategy=HeadGeometry.select(ids[shape],filiform,alternative);
        String technical;
        if(strategy==HeadGeometry.OVAL)technical=tr("Oval implementada|Oval implemented");
        else if(strategy==HeadGeometry.MANUAL)technical=tr("Estratégia específica não implementada|Specific strategy not implemented");
        else if(strategy==HeadGeometry.OVAL_ALTERNATIVE)technical=tr("Sem estratégia específica · oval alternativa experimental|No specific strategy · experimental oval alternative");
        else technical=strategy.label(UiText.english);
        addRow(foot,theme.secondaryLabel(tr("Estado técnico: |Technical status: ")+technical,12,false));
        addRow(foot,theme.secondaryLabel(tr("Avaliação científica: sem validação documentada nesta versão.|Scientific assessment: no validation documented in this release."),12,false));
        String access=strategy==HeadGeometry.MANUAL?tr("Delimitação manual disponível.|Manual tracing available."):
            (project.automaticProfileBlockReason()==null)?
                tr("Manual disponível · proposta assistida exige revisão.|Manual tracing available · review each assisted outline."):
                tr("Manual disponível · proposta bloqueada pelos limites do perfil.|Manual tracing available · profile limits block assisted tracing.");
        if(profileDraft)access=tr("Aplique ao rascunho, salve a versão e confirme seu uso no projeto.|Apply to draft, save the revision and confirm project use.");
        addRow(foot,theme.secondaryLabel(access,12,false));
        if(strategy==HeadGeometry.MANUAL||strategy==HeadGeometry.OVAL_ALTERNATIVE){
            JCheckBox useOval=new JCheckBox(tr("Usar oval alternativa (experimental)|Use alternative oval (experimental)"),alternative);
            style(useOval);useOval.addActionListener(e->{alternative=useOval.isSelected();render();});addRow(foot,useOval);
        }
        String extras=selectedNames(0,6),special=selectedNames(6,9);
        if(!extras.isEmpty())addRow(foot,theme.secondaryLabel(tr("Características: |Features: ")+extras,12,false));
        if(!special.isEmpty())addRow(foot,theme.secondaryLabel(tr("Estruturas: |Structures: ")+special,12,false));
        JButton reset=action(tr("Restaurar padrão da espécie|Restore species default"),()->restoreReference());
        reset.setPreferredSize(new Dimension(reset.getFontMetrics(reset.getFont()).stringWidth(reset.getText())+24,reset.getPreferredSize().height));reset.setEnabled(!reference().isEmpty());if(!reset.isEnabled())reset.setToolTipText(tr("Espécie sem referência cadastrada|No registered species reference"));
        JPanel controls=panel(new FlowLayout(FlowLayout.RIGHT,0,0));controls.setOpaque(false);controls.add(reset);addRow(foot,controls);addRow(footer,foot);footer.add(Box.createVerticalStrut(8));
        JPanel buttons=panel(new GridLayout(1,5,4,0));buttons.add(action(UiText.english?"Português (BR)":"English",()->{UiText.english=!UiText.english;ij.Prefs.set("asma.sperm.english",UiText.english);theme.render();render();}));
        for(int delta:new int[]{-1,1})buttons.add(action(delta<0?"A−":"A+",()->{theme.adjustFont(delta);render();}));
        buttons.add(action(tr("Cancelar|Cancel"),()->dialog.dispose()));buttons.add(theme.action("head-save",profileDraft?tr("Aplicar à edição|Apply to draft"):tr("Salvar|Save"),null,true,()->{save();dialog.dispose();}));
        ((JButton)buttons.getComponent(4)).setSelected(true);addRow(footer,buttons);root.add(footer,BorderLayout.SOUTH);root.revalidate();root.repaint();SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(y));
    }
    void save(){catalog.setProperty(prefix+"shape",ids[shape]);catalog.setProperty(prefix+"filiform",String.valueOf(filiform));catalog.setProperty(prefix+"alternative",String.valueOf(alternative));for(int i=0;i<flags.length;i++)catalog.setProperty(prefix+"feature."+i,String.valueOf(flags[i]));saved=true;}
    boolean open(JDialog owner){dialog=new JDialog(owner,"",true);PluginWindowIcon.apply(dialog);dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);dialog.setContentPane(root);render();Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();dialog.setSize(Math.min(790,screen.width),Math.min(850,screen.height));dialog.setLocationRelativeTo(owner);dialog.setVisible(true);return saved;}
}
