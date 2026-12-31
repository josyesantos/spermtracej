package spermtracej.v088test;

import ij.ImagePlus;
import ij.process.ImageProcessor;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.List;
import javax.swing.*;

/** A batch picker. Loading a thumbnail must never mark an image as opened or reviewed. */
final class BatchGallery {
    static void open(Sperm_Morphometry app) {
        SpermPanel ui=app.ui;
        if(app.jobs.isEmpty()){
            app.say(ui.t("Abra uma pasta ou um projeto para ver as miniaturas.","Open a folder or project to see thumbnails."));
            return;
        }
        JDialog dialog=new JDialog(app.frame,ui.t("Miniaturas do lote","Batch thumbnails"),true);PluginWindowIcon.apply(dialog);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JPanel grid=new JPanel(new GridLayout(0,2,6,6));
        grid.setBackground(ui.color(0));
        List<Sperm_Morphometry.Job> jobs=new java.util.ArrayList<>(app.jobs);
        JButton[] buttons=new JButton[jobs.size()];
        for(int i=0;i<buttons.length;i++){
            final int index=i;
            String name=new File(jobs.get(i).path).getName();
            JButton b=new JButton((i+1)+" · "+name);
            buttons[i]=b;b.setName("thumbnail-"+i);b.setToolTipText(name);
            b.setFont(ui.font(15,false));b.setForeground(ui.color(2));b.setOpaque(true);b.setContentAreaFilled(false);
            b.setBackground(i==app.jobIndex?ui.color(1):ui.color(0));
            b.setHorizontalTextPosition(JButton.CENTER);b.setVerticalTextPosition(JButton.BOTTOM);
            b.setPreferredSize(new Dimension(164,112));
            b.addActionListener(e->{dialog.dispose();if(index!=app.jobIndex)app.switchJob(index);});
            grid.add(b);
        }
        JPanel panel=new JPanel(new BorderLayout());panel.setBackground(ui.color(0));panel.add(grid,BorderLayout.NORTH);
        dialog.add(new JScrollPane(panel));dialog.setSize(390,330);dialog.setLocationRelativeTo(app.frame);
        SwingWorker<Void,Integer> worker=new SwingWorker<Void,Integer>(){
            final Icon[] icons=new Icon[buttons.length];
            protected Void doInBackground(){
                for(int i=0;i<buttons.length && !isCancelled();i++){
                    Sperm_Morphometry.Job job=jobs.get(i);
                    ImagePlus temporary=null;
                    try{
                        ImageProcessor source=job.cached;
                        if(source==null){
                            temporary=Sperm_Morphometry.loadJobImage(job);
                            if(temporary==null)continue;
                            source=temporary.getProcessor();
                        }
                        double factor=Math.min(136.0/source.getWidth(),77.0/source.getHeight());
                        ImageProcessor small=source.resize(Math.max(1,(int)(source.getWidth()*factor)),Math.max(1,(int)(source.getHeight()*factor)));
                        icons[i]=new ImageIcon(small.getBufferedImage());publish(i);
                    }finally{if(temporary!=null)temporary.close();}
                }
                return null;
            }
            protected void process(List<Integer> ready){for(int i:ready)buttons[i].setIcon(icons[i]);}
        };
        dialog.addWindowListener(new WindowAdapter(){
            public void windowClosed(WindowEvent event){worker.cancel(true);}
        });
        worker.execute();dialog.setVisible(true);
    }
}
