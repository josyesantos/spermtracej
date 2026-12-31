package spermtracej.v088test;

import java.awt.*;
import java.awt.event.*;
import java.net.URI;
import javax.swing.*;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLDocument;

/** Institutional information shared by the console and the report window. */
final class AboutDialog {
    static final String LATTES="https://lattes.cnpq.br/6939780655108812";
    static final String EMAIL="spermtracej@gmail.com";

    static JEditorPane content(SpermPanel theme,boolean reports){
        String subtitle=theme.t("Software científico para morfometria de cabeças espermáticas.",
            "Scientific software for sperm head morphometry.");
        String introduction=theme.t("O SpermTraceJ é um plugin para ImageJ/Fiji destinado à morfometria semiautomatizada de cabeças espermáticas de diferentes espécies animais.",
            "SpermTraceJ is an ImageJ/Fiji plugin designed for semi-automated sperm head morphometry across different animal species.");
        String credits=theme.t("Idealizado por Josye Bianca Santos e desenvolvido com assistência do ChatGPT, o SpermTraceJ promove a acessibilidade científica, a transparência metodológica, a reprodutibilidade e a pesquisa colaborativa em biologia da reprodução.",
            "Conceived by Josye Bianca Santos and developed with assistance from ChatGPT, SpermTraceJ promotes scientific accessibility, methodological transparency, reproducibility, and collaborative research in reproductive biology.");
        String license=theme.t("Consulte os termos de uso e licenciamento que acompanham a distribuição.",
            "See the terms of use and licensing accompanying the distribution.");
        String contact=theme.t("Para atualizações, sugestões e informações adicionais:",
            "For updates, suggestions, and further information:");
        String module=theme.t("O módulo Relatórios Morfométricos permite reunir projetos, organizar metadados experimentais, definir agrupamentos e filtros, consultar estatísticas descritivas e visualizar células representativas e Tendências 2D. As exportações preservam a identificação dos registros e as informações disponíveis para rastreabilidade.",
            "The Morphometric Reports module allows users to organize project collections and experimental metadata, configure groups and filters, review descriptive statistics, and visualize representative sperm cells and 2D trends. Exports preserve record identifiers and available information for traceability.");
        JEditorPane pane=new JEditorPane("text/html","");
        pane.setEditable(false);pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);
        Color bg=theme.token("panel"),fg=ReportSelectors.ink(theme,bg,true);
        pane.setFont(theme.font(14,false));pane.setBackground(bg);pane.setForeground(fg);
        pane.setMargin(new Insets(10,14,10,14));
        HTMLDocument document=(HTMLDocument)pane.getDocument();
        document.getStyleSheet().addRule(String.format("a { color: #%06x; text-decoration: underline; }",fg.getRGB()&0xffffff));
        document.getStyleSheet().addRule("p { margin-top: 3px; margin-bottom: 6px; } h3 { margin-top: 9px; margin-bottom: 4px; }");
        pane.setText("<html><body><h2>SpermTraceJ</h2><p>"+subtitle+"</p><p>"+introduction+"</p><p>"+credits+
            "</p><p>"+license+"</p><p>"+contact+"</p><p><a href='mailto:"+EMAIL+"'>"+EMAIL+"</a></p>"+
            (reports?"<h3>"+theme.t("Relatórios Morfométricos","Morphometric Reports")+"</h3><p>"+module+"</p>":"")+
            "<p>"+theme.t("Ícones da interface: Lucide Icons (lucide.dev), sob as licenças ISC e MIT aplicáveis.",
                "Interface icons: Lucide Icons (lucide.dev), under the applicable ISC and MIT licenses.")+"</p>"+
            "<p>"+theme.t("Ilustrações morfológicas elaboradas com assistência do ChatGPT (OpenAI), com base em imagens reais de microscopia.",
                "Morphological illustrations developed with the assistance of ChatGPT (OpenAI), using real microscopy images as references.")+"</p>"+
            "<p>"+theme.t("Consulte as licenças e atribuições de terceiros.","See the third-party licenses and acknowledgments.")+"</p>"+
            "<p>"+SpermPanel.RELEASE+"</p></body></html>");
        pane.setCaretPosition(0);
        pane.getAccessibleContext().setAccessibleName(theme.t("Informações sobre o SpermTraceJ","About SpermTraceJ"));
        pane.addHyperlinkListener(e->{
            if(e.getEventType()!=HyperlinkEvent.EventType.ACTIVATED)return;
            try{
                if(Desktop.isDesktopSupported()&&Desktop.getDesktop().isSupported(Desktop.Action.MAIL)){
                    Desktop.getDesktop().mail(URI.create("mailto:"+EMAIL));return;
                }
            }catch(Exception ignored){ /* The address can also be copied. */ }
            try{
                int offset=document.getText(0,document.getLength()).indexOf(EMAIL);
                if(offset>=0){pane.requestFocusInWindow();pane.select(offset,offset+EMAIL.length());}
            }catch(javax.swing.text.BadLocationException ignored){}
        });
        return pane;
    }

    static void copyEmail(java.awt.datatransfer.Clipboard clipboard){
        clipboard.setContents(new java.awt.datatransfer.StringSelection(EMAIL),null);
    }
    static URI collaborationURI(boolean en){
        return URI.create("mailto:"+EMAIL+"?subject="+(en?"Scientific%20collaboration":"Colabora%C3%A7%C3%A3o%20cient%C3%ADfica")+"%20-%20SpermTraceJ");
    }
    static void collaborate(SpermPanel theme,Component owner){
        try{
            if(Desktop.isDesktopSupported()&&Desktop.getDesktop().isSupported(Desktop.Action.MAIL)){
                Desktop.getDesktop().mail(collaborationURI(UiText.english));return;
            }
        }catch(Exception unavailable){/* Offer the address for copying. */}
        JTextField address=new JTextField(EMAIL);address.setEditable(false);address.selectAll();
        JOptionPane.showMessageDialog(owner,address,theme.t("Copiar endereço de e-mail","Copy email address"),JOptionPane.PLAIN_MESSAGE);
    }
    static JPanel informationBody(SpermPanel theme,boolean reports){
        JPanel parts=new JPanel(new BorderLayout(0,5));parts.setBackground(theme.token("panel"));
        JEditorPane text=content(theme,reports);
        HTMLDocument doc=(HTMLDocument)text.getDocument();
        try{
            javax.swing.text.Element body=doc.getDefaultRootElement().getElement(1);
            doc.insertBeforeEnd(body,"<h3>"+theme.t("Colabore com o SpermTraceJ","Collaborate with SpermTraceJ")+"</h3><p>"+
                theme.t("O SpermTraceJ busca ampliar gradualmente sua aplicação a diferentes espécies animais e técnicas de coloração por meio de colaborações científicas. Cada morfotipo requer investigação e avaliação específicas. O cadastro de espécies e colorações, por si só, não valida a detecção.","SpermTraceJ aims to gradually expand its applicability to different animal species and staining techniques through scientific collaborations. Each morphotype requires specific investigation and evaluation. Registering a species or stain does not establish detection validity.")+"</p><p>"+
                theme.t("Pesquisadores interessados em contribuir com imagens de microscopia, protocolos de preparação ou avaliações de novos perfis de detecção são convidados a entrar em contato com o projeto.","Researchers interested in contributing microscopy images, sample preparation protocols, or evaluations of new detection profiles are invited to contact the project.")+"</p><p>"+
                theme.t("No primeiro contato, descreva seu interesse. Compartilhe dados de terceiros somente com autorização.","Please describe your interest in the first message. Share third-party data only with permission.")+"</p>");
        }catch(Exception ex){throw new IllegalStateException(ex);}
        parts.add(text,BorderLayout.CENTER);
        JPanel action=new JPanel(new FlowLayout(FlowLayout.LEADING));action.setOpaque(false);
        action.add(theme.action("collaborate",theme.t("Escrever e-mail","Write email"),"lucide/mail",false,()->collaborate(theme,parts)));
        JLabel feedback=new JLabel(" ");feedback.setForeground(theme.color(2));
        action.add(theme.action("copy-email",theme.t("Copiar e-mail","Copy email"),"lucide/copy",false,()->{
            copyEmail(Toolkit.getDefaultToolkit().getSystemClipboard());
            feedback.setText(theme.t("Copiado","Copied"));
        }));
        action.add(feedback);
        parts.add(action,BorderLayout.SOUTH);text.setCaretPosition(0);return parts;
    }

    static void show(SpermPanel theme,Window owner,boolean reports){
        Component previous=owner.getFocusOwner();
        String title=theme.t("Informações","Information")+" · SpermTraceJ";
        JDialog dialog=new JDialog(owner,title,Dialog.ModalityType.DOCUMENT_MODAL);
        PluginWindowIcon.apply(dialog);
        JPanel body=new JPanel(new BorderLayout(0,8));body.setBackground(theme.color(0));
        body.setBorder(BorderFactory.createEmptyBorder(10,12,10,12));
        JPanel information=informationBody(theme,reports);
        JScrollPane scroll=new JScrollPane(information,ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getViewport().addComponentListener(new ComponentAdapter(){
            public void componentResized(ComponentEvent e){
                int width=scroll.getViewport().getExtentSize().width;
                if(width>0){JEditorPane text=(JEditorPane)((BorderLayout)information.getLayout()).getLayoutComponent(BorderLayout.CENTER);
                    text.setSize(width,Short.MAX_VALUE);information.setPreferredSize(new Dimension(width,information.getLayout().preferredLayoutSize(information).height));information.revalidate();}
            }
        });
        body.add(scroll,BorderLayout.CENTER);
        JButton close=theme.action("close-info",theme.t("Fechar","Close"),null,false,dialog::dispose);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,0,0));actions.setOpaque(false);
        JButton lattes=theme.icon("info-lattes","Abrir Currículo Lattes","Open Lattes CV","lucide/user-round",()->ij.plugin.BrowserLauncher.openURL(LATTES));
        actions.add(lattes);actions.add(Box.createHorizontalStrut(6));actions.add(close);body.add(actions,BorderLayout.SOUTH);
        dialog.setContentPane(body);dialog.getRootPane().setDefaultButton(close);
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        GraphicsConfiguration gc=owner.getGraphicsConfiguration();
        Rectangle screen=gc.getBounds();Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        dialog.setSize(Math.min(540,screen.width-insets.left-insets.right),
            Math.min(550,screen.height-insets.top-insets.bottom));
        dialog.setLocationRelativeTo(owner);dialog.setVisible(true);
        if(owner.isShowing()){
            if(previous!=null&&previous.isShowing())previous.requestFocusInWindow();
            else owner.requestFocus();
        }
    }
}
