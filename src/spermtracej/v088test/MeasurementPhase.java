package spermtracej.v088test;

import java.awt.*;
import java.util.*;
import javax.swing.*;
import static spermtracej.v088test.PortableProjects.t;

/** Immutable context for one proposal. A null Entry context denotes unrecorded history or manual drawing. */
final class MeasurementPhase {
    static final String POLICY="explicit-phase-v1";
    final String id, source, family, policy;
    final boolean applied;
    MeasurementPhase(String id,String source,String family,String policy,boolean applied){
        this.id=id;this.source=source;this.family=family;this.policy=policy;this.applied=applied;
    }
    static boolean recognized(String id){return Arrays.asList(ReportCollection.phaseIDs).contains(id);}
    static MeasurementPhase resolve(String project,String override,boolean oval){
        String id=override==null?project:override;
        String source=override!=null?"image":id.isEmpty()?"absent":"project";
        String family=!oval?"not-applicable":"post-cooling".equals(id)?"post-cooling":"ordinary";
        return new MeasurementPhase(id,source,family,POLICY,false);
    }
    MeasurementPhase confirmed(){return new MeasurementPhase(id,source+"-confirmed-ordinary",family,policy,false);}
    MeasurementPhase applied(boolean used){return new MeasurementPhase(id,source,family,policy,used);}
    void store(Properties p,String k){
        p.setProperty(k+"phase.policy",policy);p.setProperty(k+"phase.id",id);
        p.setProperty(k+"phase.source",source);p.setProperty(k+"phase.family",family);
        p.setProperty(k+"phase.applied",Boolean.toString(applied));
    }
    static MeasurementPhase read(Properties p,String k){
        if(!p.containsKey(k+"phase.policy"))return null;
        return new MeasurementPhase(p.getProperty(k+"phase.id",""),p.getProperty(k+"phase.source",""),
            p.getProperty(k+"phase.family",""),p.getProperty(k+"phase.policy"),Boolean.parseBoolean(p.getProperty(k+"phase.applied")));
    }
    static String label(String id){
        if(id.isEmpty())return t("Não informada","Unspecified");
        int i=Arrays.asList(ReportCollection.phaseIDs).indexOf(id);
        return i<0?t("ID desconhecido · ","Unknown ID · ")+id:(UiText.english?ReportCollection.phaseEN:ReportCollection.phasePT)[i];
    }
    static final class Controls extends JPanel{
        final JLabel section=new JLabel(),standard=new JLabel(),photo=new JLabel();
        final JComboBox<Object> project,image;
        final JLabel treatmentStandard=new JLabel(),treatmentPhoto=new JLabel();
        final JTextField treatment=new JTextField(22),imageTreatment=new JTextField(22);
        final JComboBox<String> treatmentScope=new JComboBox<>();
        final boolean hasImage;
        private enum Choice { INHERIT }
        Controls(String initial,String override,String imageName){this(initial,override,imageName,"",null);}
        Controls(String initial,String override,String imageName,String projectTreatment,String overrideTreatment){
            super(new GridLayout(0,1,2,2));setOpaque(false);hasImage=imageName!=null;
            project=picker(initial,false);image=picker(override,true);
            add(section);add(standard);add(project);
            if(hasImage){add(photo);photo.setToolTipText(imageName);add(image);}
            treatment.setName("project-treatment");treatment.setText(projectTreatment);
            add(treatmentStandard);add(treatment);
            if(hasImage){
                treatmentScope.setName("image-treatment-scope");imageTreatment.setName("image-treatment");
                add(treatmentPhoto);add(treatmentScope);add(imageTreatment);
                refreshTreatmentScope(overrideTreatment==null?0:overrideTreatment.isEmpty()?1:2);
                imageTreatment.setText(overrideTreatment);
                treatmentScope.addActionListener(e->imageTreatment.setEnabled(treatmentScope.getSelectedIndex()==2));
                imageTreatment.setEnabled(treatmentScope.getSelectedIndex()==2);
            }
            refresh();
        }
        private JComboBox<Object> picker(String value,boolean inherit){
            JComboBox<Object> box=new JComboBox<>();
            if(inherit)box.addItem(Choice.INHERIT);
            box.addItem("");
            for(String id:ReportCollection.phaseIDs)box.addItem(id);
            if(value!=null&&!value.isEmpty()&&!recognized(value))box.addItem(value);
            if(value==null||value.isEmpty())box.setSelectedIndex(inherit&&value!=null?1:0);else box.setSelectedItem(value);
            box.setRenderer(new DefaultListCellRenderer(){
                public Component getListCellRendererComponent(JList<?> l,Object v,int idx,boolean selected,boolean focus){
                    super.getListCellRendererComponent(l,v,idx,selected,focus);
                    setText(v==Choice.INHERIT?t("Usar fase do projeto","Use project phase"):label(Objects.toString(v,"")));
                    return this;
                }
            });return box;
        }
        String projectId(){return (String)project.getSelectedItem();}
        String override(){return image.getSelectedItem()==Choice.INHERIT?null:(String)image.getSelectedItem();}
        String treatment(){return cleanTreatment(treatment.getText());}
        String treatmentOverride(){
            if(!hasImage||treatmentScope.getSelectedIndex()==0)return null;
            return treatmentScope.getSelectedIndex()==1?"":cleanTreatment(imageTreatment.getText());
        }
        boolean validTreatment(){
            return !hasImage||treatmentScope.getSelectedIndex()!=2||!cleanTreatment(imageTreatment.getText()).isEmpty();
        }
        private static String cleanTreatment(String raw){return raw.trim().replaceAll("[\\p{Cntrl}]"," ");}
        private void refreshTreatmentScope(int index){
            treatmentScope.setModel(new DefaultComboBoxModel<>(new String[]{
                t("Herdar tratamento do projeto","Inherit project treatment"),
                t("Sem tratamento nesta imagem","No treatment for this image"),
                t("Informar tratamento da imagem","Enter image treatment")
            }));
            treatmentScope.setSelectedIndex(Math.max(0,index));
        }
        void refresh(){
            section.setText(t("Condição experimental","Experimental condition"));
            standard.setText(t("Fase padrão do projeto","Default project phase"));standard.setLabelFor(project);
            String path=Objects.toString(photo.getToolTipText(),"");
            String name=path.substring(Math.max(path.lastIndexOf('/'),path.lastIndexOf('\\'))+1);
            if(name.length()>48)name=name.substring(0,20)+"…"+name.substring(name.length()-24);
            photo.setText(t("Fase da imagem · ","Image phase · ")+name);
            photo.setLabelFor(image);
            image.setToolTipText(path);
            image.getAccessibleContext().setAccessibleDescription(path);
            treatmentStandard.setText(t("Tratamento experimental do projeto (opcional)","Project experimental treatment (optional)"));
            treatmentStandard.setLabelFor(treatment);
            treatmentPhoto.setText(t("Tratamento da imagem: ","Image treatment: ")+name);
            treatmentPhoto.setLabelFor(treatmentScope);
            imageTreatment.getAccessibleContext().setAccessibleName(t("Nome do tratamento da imagem","Image treatment name"));
            treatmentPhoto.setToolTipText(path);
            if(hasImage)refreshTreatmentScope(treatmentScope.getSelectedIndex());
            project.repaint();image.repaint();
        }
    }
}
