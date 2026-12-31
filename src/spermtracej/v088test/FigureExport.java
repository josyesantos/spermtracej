package spermtracej.v088test;

import java.io.*;
import java.nio.file.*;
import java.util.Locale;
import javax.swing.*;

final class FigureExport {
    final ReportView view;
    final AnalysisPlan plan;
    TrendsPanel panel;
    RepresentativeGallery gallery;
    boolean busy;
    interface Writer {void write(Path path,String format)throws IOException;}
    FigureExport(ReportView view,AnalysisPlan plan){this.view=view;this.plan=plan;}
    boolean ready(){
        return !busy&&view.w.analysis.reportMode==2&&view.w.analysis.published==plan&&panel!=null&&panel.complete
            &&panel.trends.groups.values().stream().anyMatch(group->group.used>0);
    }
    boolean current(){
        return view.w.analysis.published==plan&&view.w.analysis.result==view.results&&plan.projects.stream().noneMatch(AnalysisPlan::sourceChanged);
    }
    void dialog(String format){
        if(!ready()||!current()){message(view.t("Gere novamente o relatório.","Generate the report again."));return;}
        ScientificFigure figure=new ScientificFigure(panel.trends,plan,panel.occupancy,UiText.english,
            view.w.collectionFile==null?view.t("Coleção sem nome","Untitled collection"):view.w.collectionFile.getName(),
            view.w.analysis.factors(plan.config.factors),view.w.analysis.filters(plan.config));
        save(format,panel.occupancy?"STJ-occupancy":"STJ-outlines",figure::write);
    }
    boolean representativesReady(){
        return !busy&&current()&&view.w.analysis.reportMode==1&&gallery!=null
            &&view.results.groups.values().stream().anyMatch(group->group.representative!=null);
    }
    void representatives(String format,boolean single){
        if(!representativesReady()||(single&&gallery.selectedKey==null))return;
        RepresentativeFigure figure=new RepresentativeFigure(gallery,single);
        save(format,single?"STJ-cell":"STJ-cells",figure::write);
    }
    void save(String format,String base,Writer figure){
        JFileChooser chooser=view.w.chooser(format);
        chooser.setSelectedFile(new File(base+"."+format));
        if(chooser.showSaveDialog(view.w.root)!=JFileChooser.APPROVE_OPTION)return;
        String name=chooser.getSelectedFile().getAbsolutePath();
        if(!name.toLowerCase(Locale.ROOT).endsWith("."+format))name+="."+format;
        final Path dest=Paths.get(name);
        if(Files.exists(dest)){message(view.t("Escolha um novo nome para preservar o arquivo existente.","Choose a new name to preserve the existing file."));return;}
        if(!current())return;
        busy=true;
        new SwingWorker<Void,Void>(){
            Path temp;
            protected Void doInBackground()throws Exception{
                temp=Files.createTempFile(dest.getParent(),".spermtracej-","."+format);figure.write(temp,format);return null;
            }
            protected void done(){
                String status;
                try{
                    get();
                    if(!current())throw new IOException(view.t("Relatório desatualizado.","Outdated report."));
                    Files.move(temp,dest);status=view.t("Figura salva em ","Figure saved to ")+dest;
                }catch(Exception e){Throwable cause=e.getCause()==null?e:e.getCause();status=view.t("Falha na exportação · ","Export failed · ")+cause;}
                finally{
                    busy=false;if(temp!=null)try{Files.deleteIfExists(temp);}catch(IOException cleanup){temp.toFile().deleteOnExit();}
                }
                message(status);
            }
        }.execute();
    }
    void message(String msg){JOptionPane.showMessageDialog(view.w.root,msg);}
}
