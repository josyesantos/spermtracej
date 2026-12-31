package spermtracej.v088test;

import ij.IJ;
import ij.ImagePlus;
import ij.gui.Line;
import ij.gui.Roi;
import ij.io.RoiEncoder;
import ij.measure.Calibration;
import ij.measure.Measurements;
import ij.measure.ResultsTable;
import ij.process.ImageProcessor;
import ij.process.ImageStatistics;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Handles batch calculations and files separately from interactive tool state. */
final class BatchExporter {
    private BatchExporter() {}

    static void exportBatch(
        List<Sperm_Morphometry.Job> jobs,
        Map<Integer, List<Sperm_Morphometry.Entry>> entries,
        Map<Integer, Double> confirmed,
        File folder,
        Double batchScale,
        boolean useBatchScale,
        int batchWidth,
        int batchHeight
    ) throws Exception { exportBatch(jobs,entries,confirmed,folder,batchScale,useBatchScale,batchWidth,batchHeight,new SpeciesSettings()); }

    static void exportBatch(List<Sperm_Morphometry.Job> jobs,Map<Integer,List<Sperm_Morphometry.Entry>> entries,Map<Integer,Double> confirmed,File folder,Double batchScale,boolean useBatchScale,int batchWidth,int batchHeight,SpeciesSettings settings) throws Exception {
        writeProfileAudit(null,jobs,entries,settings);
        ExportTransaction.bundle(folder,staged->writeBatch(jobs,entries,confirmed,staged,batchScale,useBatchScale,
                batchWidth,batchHeight,settings));
    }

    private static void writeBatch(List<Sperm_Morphometry.Job> jobs,Map<Integer,List<Sperm_Morphometry.Entry>> entries,
            Map<Integer,Double> confirmed,File folder,Double batchScale,boolean useBatchScale,
            int batchWidth,int batchHeight,SpeciesSettings settings)throws Exception {
        writeProfileAudit(null,jobs,entries,settings);
        List<Object[]> cells = new ArrayList<>();
        List<Object[]> images = new ArrayList<>();
        images.add(new Object[]{
            "Arquivo", "Ordem", "Situacao", "Celulas_aceitas", "Pendentes", "Descartadas",
            "Largura_px", "Altura_px", "um_por_pixel", "Calibracao_confirmada", "Pasta", "Especie", "Coloracao", "Perfil_ID", "Status_perfil", "Versao_perfil", "Origem_calibracao", "Diagnostico_calibracao"
        });

        int index = 0;
        for (Sperm_Morphometry.Job job : jobs) {
            index++;
            boolean loadedHere = job.image == null;
            ImagePlus image = loadedHere ? Sperm_Morphometry.loadJobImage(job) : job.image;
            String name = new File(job.path).getName();
            String path = new File(job.path).getParent();

            if (image == null) {
                images.add(new Object[]{name, index, "NAO_ABERTA", 0, 0, 0, null, null, null, "NAO", path,settings.species,CatalogLabels.display(7,settings.stain,UiText.english),settings.profileId,settings.profileStatus,settings.profileVersion});
                continue;
            }
            try {
                if (!supported(image)) {
                    images.add(new Object[]{
                        name, index, "FORMATO_NAO_SUPORTADO", 0, 0, 0,
                        image.getWidth(), image.getHeight(), null, "NAO", path,settings.species,CatalogLabels.display(7,settings.stain,UiText.english),settings.profileId,settings.profileStatus,settings.profileVersion
                    });
                    continue;
                }

                List<Sperm_Morphometry.Entry> measurements = entriesFor(image, job, entries);
                ReportCalibration.Decision decision=ReportCalibration.forImage(job,image,confirmed.get(image.getID()),
                        batchScale,useBatchScale,batchWidth,batchHeight);
                boolean calibrated=decision.valid();
                int accepted = 0;
                int pending = 0;
                int rejected = 0;
                Map<Sperm_Morphometry.Entry,Row> rows=measure(image,measurements,decision);
                boolean geometryPending=false;

                    for (Sperm_Morphometry.Entry entry : measurements) {
                        if ("PENDENTE".equals(entry.status)) pending++;
                        if ("DESCARTADO".equals(entry.status)) rejected++;
                        if (!"ACEITO".equals(entry.status)) continue;

                        accepted++;
                        Row row=rows.get(entry);
                        double[] values=row.outline.values;
                        geometryPending|=row.outline.issue()!=null;
                        cells.add(new Object[]{
                            name, entry.id, value(values[0]),value(values[1]),value(values[2]),value(values[3]),
                            calibrated ? decision.scale : null, calibrated ? "SIM" : "NAO",
                            entry.method, Sperm_Morphometry.dimensionMethod(entry),
                            value(row.aux[0]),value(row.aux[1]),value(row.aux[2]),value(row.aux[3]),
                            entry.status, IJ.getVersion(), path, value(row.aux[4]),value(row.aux[5]),
                            settings.species,CatalogLabels.display(7,settings.stain,UiText.english),
                            entry.detectionProfileId.isEmpty()?settings.profileId:entry.detectionProfileId,
                            entry.detectionProfileStatus.isEmpty()?settings.profileStatus:entry.detectionProfileStatus,
                            entry.detectionProfileVersion==0?settings.profileVersion:entry.detectionProfileVersion
                        });
                    }

                images.add(new Object[]{
                    name, index,
                    decision.origin==ReportCalibration.CONFLICT?"CONFLITO_CALIBRACAO":
                    pending > 0 || geometryPending ? "COM_PENDENCIAS" : job.reviewed ? "REVISADA" : "EM_REVISAO",
                    accepted, pending, rejected, image.getWidth(), image.getHeight(),
                    calibrated ? decision.scale : null, calibrated ? "SIM" : "NAO", path,settings.species,CatalogLabels.display(7,settings.stain,UiText.english),settings.profileId,settings.profileStatus,settings.profileVersion,decision.origin.name(),decision.detail()
                });
                File subfolder = new File(folder, String.format("%03d_", index) + safeName(name));
                if (!subfolder.mkdirs()) throw new java.io.IOException(UiText.get("Falha ao salvar ROIs"));
                writeSession(image,measurements,subfolder,decision,rows);
            } finally {
                if (loadedHere) image.close();
            }
        }
        writeProfileAudit(folder,jobs,entries,settings);
        ExcelLote.writeBatch(folder, cells, images, UiText.english);
    }

    private static void writeProfileAudit(File folder,List<Sperm_Morphometry.Job> jobs,Map<Integer,List<Sperm_Morphometry.Entry>> entries,SpeciesSettings settings)throws Exception{
        java.util.Properties audit=new java.util.Properties();audit.setProperty("schema.version","1");audit.setProperty("project.profile.species_component",settings.speciesProfileId);audit.setProperty("project.profile.stain_component",settings.stainProfileId);audit.setProperty("project.species",settings.species);audit.setProperty("project.stain",settings.stain);audit.setProperty("project.profile.id",settings.profileId);audit.setProperty("project.profile.status",settings.profileStatus);audit.setProperty("project.profile.version",Integer.toString(settings.profileVersion));audit.setProperty("project.profile.snapshot",java.util.Objects.toString(settings.snapshot(),""));
        LinkedHashMap<String,String> snapshots=new LinkedHashMap<String,String>();int jobIndex=0;for(Sperm_Morphometry.Job job:jobs){List<Sperm_Morphometry.Entry> list=job.image==null?job.savedEntries:entries.get(job.image.getID());if(list==null)list=job.savedEntries;if(list==null)list=Collections.emptyList();for(Sperm_Morphometry.Entry entry:list){String id=entry.detectionProfileId.isEmpty()?settings.profileId:entry.detectionProfileId;int version=entry.detectionProfileVersion==0?settings.profileVersion:entry.detectionProfileVersion;String key=id+"@"+version;String raw=entry.detectionSnapshot.isEmpty()&&entry.detectionProfileId.isEmpty()?java.util.Objects.toString(settings.snapshot(),""):entry.detectionSnapshot;
            String previous=snapshots.put(key,raw);
            if(previous!=null&&!previous.equals(raw)&&!(SpeciesSettings.verifiable(previous)&&SpeciesSettings.verifiable(raw)&&DetectionProfiles.Parameters.fromSnapshot(previous).v.equals(DetectionProfiles.Parameters.fromSnapshot(raw).v)))
                throw new java.io.IOException(PortableProjects.t("Exportação suspensa. Parâmetros distintos para ","Export stopped. Different snapshots for ")+key);
            audit.setProperty("job."+jobIndex+".entry."+entry.id+".profile",key);}jobIndex++;}audit.setProperty("snapshot.count",Integer.toString(snapshots.size()));int n=0;for(Map.Entry<String,String> e:snapshots.entrySet()){audit.setProperty("snapshot."+n+".id",e.getKey());audit.setProperty("snapshot."+n+".parameters",e.getValue());n++;}if(folder==null)return;try(FileOutputStream out=new FileOutputStream(new File(folder,"detection_profiles.properties"))){audit.store(out,"Profile snapshots used by this export");}
    }
    private static boolean supported(ImagePlus image) {
        return image.getBitDepth() == 24 && image.getStackSize() == 1;
    }

    private static List<Sperm_Morphometry.Entry> entriesFor(
        ImagePlus image,
        Sperm_Morphometry.Job job,
        Map<Integer, List<Sperm_Morphometry.Entry>> entries
    ) {
        List<Sperm_Morphometry.Entry> current = entries.get(image.getID());
        if (current != null && !current.isEmpty()) return current;
        return job.savedEntries == null ? Collections.<Sperm_Morphometry.Entry>emptyList() : job.savedEntries;
    }

    static ImagePlus measurementCopy(ImagePlus image, Calibration calibration) {
        ImagePlus copy = new ImagePlus("medicao", image.getProcessor().duplicate());
        copy.setIgnoreGlobalCalibration(true);
        copy.setCalibration(calibration.copy());
        return copy;
    }

    private static String safeName(String name) {
        return name.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    static void saveData(
        ImagePlus image,
        List<Sperm_Morphometry.Entry> entries,
        File folder,
        boolean useCalibration,
        Calibration calibrationOverride
    ) throws Exception {
        Calibration metadata=calibrationOverride==null?image.getLocalCalibration():calibrationOverride;
        ReportCalibration.Evidence evidence=ReportCalibration.Evidence.of(metadata);
        // Public adapter for callers explicitly requesting physical or pixel output.
        ReportCalibration.Decision decision=ReportCalibration.decide(useCalibration?metadata.pixelWidth:null,
                null,evidence,ReportCalibration.Evidence.of(image.getLocalCalibration()),Double.NaN,false);
        saveData(image,entries,folder,decision);
    }

    static void saveData(ImagePlus image,List<Sperm_Morphometry.Entry> entries,File folder,
                         ReportCalibration.Decision decision)throws Exception{
        ExportTransaction.bundle(folder,staged->writeSession(image,entries,staged,decision,measure(image,entries,decision)));
    }

    private static final class Row {
        final OutlineMeasurements outline;
        final double[] aux=new double[6];
        Row(OutlineMeasurements outline){this.outline=outline;Arrays.fill(aux,Double.NaN);}
    }

    private static Double value(double n){return Double.isFinite(n)?n:null;}

    private static Map<Sperm_Morphometry.Entry,Row> measure(ImagePlus image,List<Sperm_Morphometry.Entry> entries,
                                                            ReportCalibration.Decision decision){
        Map<Sperm_Morphometry.Entry,Row> rows=new IdentityHashMap<>();
        ImagePlus work=measurementCopy(image,decision.calibration());
        try{
            for(Sperm_Morphometry.Entry entry:entries){
                if(!"ACEITO".equals(entry.status))continue;
                Row row=new Row(OutlineMeasurements.resolve(entry.roi,entry.axis,entry.width,
                    image.getWidth(),image.getHeight(),decision.valid()?decision.scale:1));
                rows.put(entry,row);
                if(row.outline.geometryIssue!=null)continue;
                Roi roi=(Roi)entry.roi.clone();
                work.setRoi(roi);
                ImageStatistics stats=work.getStatistics(Measurements.AREA|Measurements.ELLIPSE);
                double[] feret=roi.getFeretValues();
                ImageProcessor processor=work.getProcessor();processor.setRoi(roi);
                ImageStatistics location=ImageStatistics.getStatistics(processor,Measurements.CENTROID,null);
                row.aux[0]=stats.major;row.aux[1]=stats.minor;row.aux[2]=feret[0];row.aux[3]=feret[2];
                row.aux[4]=location.xCentroid;row.aux[5]=location.yCentroid;
            }
        }finally{work.close();}
        return rows;
    }

    private static void writeSession(ImagePlus image,List<Sperm_Morphometry.Entry> entries,File folder,
                                     ReportCalibration.Decision decision,Map<Sperm_Morphometry.Entry,Row> rows)throws Exception{
        ResultsTable results=new ResultsTable();
        StringBuilder history=new StringBuilder("id,status,metodo,clique_x_px,clique_y_px\n");
        StringBuilder integrity=new StringBuilder("image\tid\treview_status\tgeometry\tscale_origin\tarea\tperimeter\tlength\twidth\tissue\n");
        try(ZipOutputStream accepted=new ZipOutputStream(new FileOutputStream(new File(folder,"ROIs_ACEITAS.zip")));
            ZipOutputStream all=new ZipOutputStream(new FileOutputStream(new File(folder,"TODOS_CONTORNOS.zip")))){
            for(Sperm_Morphometry.Entry entry:entries){
                Roi roi=(Roi)entry.roi.clone();roi.setName("cabeca_"+entry.id);
                addRoi(all,entry.status+"_cabeca_"+entry.id+".roi",roi);appendHistory(history,entry);
                Row row=rows.get(entry);
                integrity.append(tsv(Sperm_Morphometry.originalName(image))).append('\t').append(entry.id).append('\t')
                        .append(entry.status).append('\t');
                if(row==null){integrity.append("NOT_MEASURED\t").append(decision.origin).append("\tNA\tNA\tNA\tNA\t\n");continue;}
                integrity.append(row.outline.geometryIssue==null?"VALID":"INVALID").append('\t').append(decision.origin);
                for(double v:row.outline.values)integrity.append('\t').append(Double.isFinite(v)?decision.unit():"NA");
                integrity.append('\t').append(tsv(row.outline.issue())).append('\n');
                addRoi(accepted,"cabeca_"+entry.id+".roi",roi);
                addResultRow(image,entry,decision,row,results);
            }
        }
        if(results.size()>0){
            results.setPrecision(7);
            String filename=decision.valid()?"medidas_IMAGEJ_um.csv":"medidas_IMAGEJ_PIXELS.csv";
            results.saveAs(new File(folder,filename).getPath());
        }
        write(new File(folder,"historico.csv"),history.toString());
        write(new File(folder,"integridade_medidas.tsv"),integrity.toString());
        writeDimensionLines(entries,folder,rows);
        writeImageMetadata(image,folder,decision.valid(),image.getLocalCalibration());
        write(new File(folder,"decisao_calibracao.txt"),decision.origin.name()+" · "+decision.unit()+"\n"+decision.detail()+"\n");
    }

    private static String tsv(String value){
        return value==null?"":value.replace('\t',' ').replace('\r',' ').replace('\n',' ');
    }

    private static void addRoi(ZipOutputStream zip, String name, Roi roi) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(RoiEncoder.saveAsByteArray(roi));
        zip.closeEntry();
    }

    private static void appendHistory(StringBuilder history, Sperm_Morphometry.Entry entry) {
        history.append(entry.id).append(',').append(entry.status).append(',').append(entry.method).append(',')
            .append(entry.clickX).append(',').append(entry.clickY).append('\n');
    }

    private static void addResultRow(ImagePlus image,Sperm_Morphometry.Entry entry,
            ReportCalibration.Decision decision,Row row,ResultsTable results){
        boolean useCalibration=decision.valid();
        double[] values=row.outline.values;
        results.incrementCounter();
        results.addValue("Arquivo", Sperm_Morphometry.originalName(image));
        results.addValue("Titulo_imagem", image.getTitle());
        results.addValue("Cabeca", entry.id);
        results.addValue("Status", entry.status);
        results.addValue("Metodo", entry.method);
        results.addValue("Variacao_clique_pct_original", 100 * entry.sensitivity);
        if(Double.isInfinite(entry.sensitivity))results.addValue("Variacao_clique_info",PortableProjects.t("Falha em clique deslocado","Shifted click failed"));
        measureValue(results,"Area",values[0]);
        measureValue(results,"Perim.",values[1]);
        measureValue(results,"Comprimento",values[2]);
        measureValue(results,"Largura",values[3]);
        results.addValue("Metodo_dimensoes", Sperm_Morphometry.dimensionMethod(entry));
        measureValue(results,"Major",row.aux[0]);
        measureValue(results,"Minor",row.aux[1]);
        measureValue(results,"Feret",row.aux[2]);
        measureValue(results,"MinFeret",row.aux[3]);
        results.addValue("Unidade", useCalibration ? "um" : "pixel");
        results.addValue("um_por_pixel", useCalibration ? decision.scale : Double.NaN);
        results.addValue("ImageJ", IJ.getVersion());
    }

    private static void measureValue(ResultsTable results,String label,double value){
        if(Double.isFinite(value))results.addValue(label,value);
        else results.addValue(label,"NA");
    }

    private static void writeDimensionLines(List<Sperm_Morphometry.Entry> entries,File folder,
            Map<Sperm_Morphometry.Entry,Row> rows)throws Exception {
        File file = new File(folder, "LINHAS_DIMENSOES.zip");
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
            for (Sperm_Morphometry.Entry entry : entries) {
                if (!"ACEITO".equals(entry.status)) continue;
                double[] dimensions=rows.get(entry).outline.lines;
                String[] names = {"Comprimento", "Largura"};
                for (int i = 0; i < names.length; i++) {
                    if(!Double.isFinite(dimensions[8+i]))continue;
                    Line line = Sperm_Morphometry.borderLine(dimensions, i * 4);
                    line.setName("cabeca_" + entry.id + "_" + names[i]);
                    zip.putNextEntry(new ZipEntry(line.getName() + ".roi"));
                    zip.write(RoiEncoder.saveAsByteArray(line));
                    zip.closeEntry();
                }
            }
        }
    }

    private static void writeImageMetadata(ImagePlus image, File folder, boolean calibrated, Calibration original) throws Exception {
        String metadata = "Arquivo_original=" + Sperm_Morphometry.originalName(image) + "\n" +
            "Titulo_imagem=" + image.getTitle() + "\n" +
            "Largura=" + image.getWidth() + "\n" +
            "Altura=" + image.getHeight() + "\n" +
            "SHA256_pixels_RGB=" + Sperm_Morphometry.pixelHash(image) + "\n" +
            "Calibracao_confirmada=" + calibrated + "\n" +
            "PixelWidth_original=" + original.pixelWidth + "\n" +
            "Unidade_original=" + original.getUnit() + "\n" +
            "Algoritmo=clique_java_v1\n" +
            "Versao_ImageJ=" + IJ.getVersion() + "\n" +
            "Protótipo: revisão visual não é validação de precisão.\n";
        write(new File(folder, "imagem_e_escala.txt"), metadata);
    }

    private static void write(File file, String text) throws Exception {
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8")) {
            writer.write(text);
        }
    }
}
