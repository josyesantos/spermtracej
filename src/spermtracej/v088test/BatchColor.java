package spermtracej.v088test;

import ij.ImagePlus;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;

/** One source photograph at a time. Commits complete parameter triples on Swing's event thread. */
final class BatchColor {
    final Sperm_Morphometry app;
    final SpermPanel panel;
    volatile boolean stop;
    int adjusted, skipped, failed;
    BatchColor(Sperm_Morphometry app,SpermPanel panel){this.app=app;this.panel=panel;}
    String t(String pt,String en){return panel.t(pt,en);}
    void open(){
        if(app.jobs.isEmpty()||app.saving){app.say(t("Abra um lote e aguarde o término do salvamento.","Open a batch and wait for any save to finish."));return;}
        String title=t("Auto Lote","Auto Batch");
        JCheckBox overwrite=new JCheckBox(t("Substituir também os ajustes manuais","Replace manual adjustments too"));
        Object[] explanation={t("Ajustar individualmente as imagens do lote?","Adjust each batch image individually?"),
            t("As fotografias originais serão preservadas.","Original photographs will be preserved."),overwrite};
        Object[] choices={t("Cancelar","Cancel"),t("Aplicar ao lote","Apply to batch")};
        if(JOptionPane.showOptionDialog(app.frame,explanation,title,JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,choices,choices[0])!=1)return;
        final List<Sperm_Morphometry.Job> jobs=new ArrayList<>(app.jobs);
        final boolean replace=overwrite.isSelected();
        JDialog dialog=new JDialog(app.frame,title,true);PluginWindowIcon.apply(dialog);
        JProgressBar bar=new JProgressBar(0,jobs.size());bar.setStringPainted(true);bar.setString("0 / "+jobs.size());
        JButton cancel=new JButton(t("Cancelar","Cancel"));
        Runnable requestStop=()->{stop=true;cancel.setEnabled(false);};
        cancel.addActionListener(e->requestStop.run());dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){requestStop.run();}});
        JPanel body=new JPanel(new BorderLayout(8,8));body.setBorder(BorderFactory.createEmptyBorder(12,14,12,14));
        body.add(bar);body.add(cancel,BorderLayout.SOUTH);dialog.setContentPane(body);dialog.pack();dialog.setLocationRelativeTo(app.frame);
        new SwingWorker<Void,Void>(){
            protected Void doInBackground()throws Exception{
                for(int i=0;i<jobs.size()&&!stop;i++){
                    Sperm_Morphometry.Job job=jobs.get(i);
                    try{BatchColor.this.process(job,replace);}catch(Exception ex){failed++;String detail=job.path+" — "+ex;SwingUtilities.invokeLater(()->app.debug(detail));}
                    final int n=i+1;SwingUtilities.invokeLater(()->{bar.setValue(n);bar.setString(n+" / "+jobs.size());});
                }
                return null;
            }
            protected void done(){dialog.dispose();try{get();app.say(completion(title));}
                catch(Exception ex){app.debugError(title,ex);app.say(title+" · "+ex.getMessage());}}
        }.execute();dialog.setVisible(true);
    }
    String completion(String title){
        return title+" · "+(stop?t("Cancelado","Cancelled"):t("Concluído","Completed"))+
            t("\nAjustadas ","\nAdjusted ")+adjusted+t(" · Preservadas "," · Preserved ")+skipped+t(" · Erros "," · Errors ")+failed;
    }
    void process(Sperm_Morphometry.Job job,boolean replace)throws Exception{
        if(stop)return;
        if("manual".equals(job.colorMode)&&!replace){skipped++;return;}
        ImagePlus source=job.image;
        boolean temporary=source==null;
        if(temporary)source=Sperm_Morphometry.loadJobImage(job);
        int[] values;
        try{values=ColorPreview.automatic(source);}finally{if(temporary&&source!=null)source.flush();}
        SwingUtilities.invokeAndWait(()->{
            if(stop)return;
            if(job.image!=null&&job.image==app.active){app.preview.apply(job.image,values);panel.updateColorValues(job.image);}
            job.colorValues=values;job.colorMode="batch";app.scheduleAutosave();adjusted++;
        });
    }
}
