package spermtracej.v088test;

import ij.ImagePlus;
import ij.gui.Roi;
import ij.measure.Measurements;
import java.io.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import static spermtracej.v088test.PortableProjects.t;

/** One explicit comparison of a selected contour, with no persistent active reference. */
final class ReferenceComparison {
    static Properties compare(Sperm_Morphometry app, ReferenceStore.Revision ref)throws IOException{
        ImagePlus image=app.active;
        Sperm_Morphometry.Entry cell=app.selected;
        if(image==null||cell==null||cell.roi==null||!app.objects(image).contains(cell)||"DESCARTADO".equals(cell.status))
            throw new IOException(t("Selecione uma célula na imagem atual.","Select a cell in the current image."));
        if(!app.calibrated(image))throw new IOException(t("Confirme a calibração da imagem.","Confirm the image calibration."));
        String stain=ref.data.getProperty("stain","");
        if(!app.speciesSettings.species.equals(ref.data.getProperty("species")) ||
            (ProfileTrail.unknownStain(stain)||!CatalogLabels.stainKey(app.speciesSettings.stain,null).equals(CatalogLabels.stainKey(stain,null))))
            throw new IOException(t("Espécie ou coloração incompatível com o projeto.","Species or stain is incompatible with the project."));
        Properties record=new Properties();
        record.setProperty("schema","1");record.setProperty("method","observed-minus-reference-mean.v1");
        record.setProperty("assistance","explicit.single.cell");record.setProperty("reference.id",ref.id.toString());
        record.setProperty("reference.checksum",ref.data.getProperty("integrity.sha256"));
        record.setProperty("reference.version",String.valueOf(ref.version));
        for(String k:new String[]{"species","stain","phase","name"})record.setProperty("reference."+k,ref.data.getProperty(k,""));
        record.setProperty("project.stain",app.speciesSettings.stain);
        record.setProperty("project",app.projectFile==null?"":app.projectFile.getAbsolutePath());
        record.setProperty("image",Sperm_Morphometry.originalName(image));record.setProperty("image.session.id",String.valueOf(image.getID()));
        record.setProperty("cell",String.valueOf(cell.id));record.setProperty("status",cell.status);
        Sperm_Morphometry.Job job=app.jobFor(image);
        if(job!=null){record.setProperty("image.path",job.path);record.setProperty("job.index",Integer.toString(app.jobs.indexOf(job)));}
        record.setProperty("utc",java.time.Instant.now().toString());
        double scale=app.calibrationFor(image).scale;
        record.setProperty("scale.um_per_px",String.valueOf(scale));
        OutlineMeasurements measurement=OutlineMeasurements.resolve(cell.roi,cell.axis,cell.width,
                image.getWidth(),image.getHeight(),scale);
        if(measurement.geometryIssue!=null)throw new IOException(measurement.geometryIssue);
        record.setProperty("axis.px",Arrays.toString(cell.axis));record.setProperty("width.px",Arrays.toString(cell.width));
        record.setProperty("roi.base64",Base64.getEncoder().encodeToString(ij.io.RoiEncoder.saveAsByteArray(cell.roi)));
        double[] values=measurement.values;
        boolean compared=false;
        for(int i=0;i<values.length;i++){
            String key=ReferenceStore.measures[i],mean=ref.data.getProperty(key+".mean");
            if(!Double.isFinite(values[i]) || values[i]<=0)continue;
            BigDecimal observed=BigDecimal.valueOf(values[i]);
            record.setProperty(key+".observed",observed.toString());if(mean==null)continue;
            record.setProperty(key+".mean",mean);
            record.setProperty(key+".difference",observed.subtract(new BigDecimal(mean)).toString());compared=true;
        }
        if(!compared)throw new IOException(t("Sem medida observada com média de referência disponível.","No observed measure has an available reference mean."));
        record.setProperty("integrity.sha256",ReferenceStore.checksum(record));return record;
    }
    static Path record(ReferenceStore store,Properties data)throws IOException{
        return store.locked(()->{
            for(ReferenceStore.Revision r:store.all()){
                if(r.id.toString().equals(data.getProperty("reference.id")) && String.valueOf(r.version).equals(data.getProperty("reference.version"))
                   && r.data.getProperty("integrity.sha256").equals(data.getProperty("reference.checksum")))return writeReceipt(store,data);
            }
            throw new IOException(t("A referência mudou. Selecione-a novamente.","The reference changed. Select it again."));
        });
    }
    private static Path writeReceipt(ReferenceStore store,Properties data)throws IOException{
        Path folder=store.directory.resolve("comparisons");Files.createDirectories(folder);
        Path tmp=Files.createTempFile(folder,"comparison-",".tmp");
        Path dest=folder.resolve(UUID.randomUUID()+".properties");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp.toFile())){data.store(out,"SpermTraceJ");out.getFD().sync();}
            Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);return dest;
        }finally{Files.deleteIfExists(tmp);}
    }
}
