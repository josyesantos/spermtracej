package spermtracej.v088test;

import ij.ImagePlus;
import ij.io.FileInfo;
import ij.io.FileSaver;
import ij.io.Opener;
import ij.io.RoiDecoder;
import ij.io.RoiEncoder;
import ij.io.TiffDecoder;
import ij.measure.Calibration;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Portable projects store each source image once and keep measurements as ImageJ ROIs. */
public class ProjetoSapajus {
    static final long MAX_PROJECT_FILE_BYTES=32L*1024*1024*1024;
    static final long MAX_PROJECT_EXPANDED_BYTES=32L*1024*1024*1024;
    static final long MAX_IMAGE_ENTRY_BYTES=512L*1024*1024;
    static final long MAX_PROPERTIES_ENTRY_BYTES=8L*1024*1024;
    static final long MAX_ROI_ENTRY_BYTES=1024L*1024;
    static final long MAX_IMAGE_PIXELS=100_000_000L;
    static final int MAX_ARCHIVE_ENTRIES=600_100;
    static final int MAX_ROIS_PER_IMAGE=10_000;
    static final long MAX_ROIS_PER_PROJECT=100_000L;
    public static class Data {
        String projectPhase="",projectTreatment="";
        boolean treatmentRecorded;
        Properties extensions=new Properties();
        public List<Sperm_Morphometry.Job> jobs=new ArrayList<Sperm_Morphometry.Job>();
        public Map<Integer,List<Sperm_Morphometry.Entry>> entries=new LinkedHashMap<Integer,List<Sperm_Morphometry.Entry>>();
        public Map<Integer,Double> confirmed=new HashMap<Integer,Double>();
        public int index=-1,selectedId=-1,w=0,h=0;
        public Double shared;
        public boolean same=true;
        public boolean stateOnly;
        public File sourceProject;
        public String recoverySession;
        public String species=SpeciesSettings.REFERENCE_SPECIES, stain=SpeciesSettings.REFERENCE_STAIN, profileId=SpeciesSettings.DEFAULT_PROFILE, profileStatus=DetectionProfiles.IN_DEVELOPMENT, profileSnapshot=new DetectionProfiles.Parameters().snapshot();
        public int profileVersion=1; public String profileUse="";
        public String speciesProfileId="species.sapajus-apella.v1",stainProfileId="stain.eosina-nigrosina.v1",taxonomySnapshot="";
    }
    private static final java.util.regex.Pattern HEADER_KEYS=java.util.regex.Pattern.compile(
        "format|version|plugin|stateOnly|sourceProject|recovery\\.session|jobs|index|selected|shared|same|reference\\.(width|height)"
        +"|project\\.(phase\\.(id|policy)|treatment|species|stain|species\\.taxonomy\\.snapshot|profile\\.(id|confirmed|status|version|snapshot|species_component|stain_component))"
        +"|job\\.\\d+\\.(path|name|opened|width|height|rgb|sha256|pixelWidth|pixelHeight|unit|confirmed|reviewed|entries|phase\\.override|treatment\\.override|color\\.([0-2]|mode)|source\\.(project|entry)"
        +"|calibration\\.(input|unit|um|pixels|image|imageId|confirmationId|imageScope)"
        +"|entry\\.\\d+\\.(id|status|method|x|y|sensitivity|axis|axis\\.[0-3]|width\\.[0-3]|geometry\\.strategy|profile\\.(id|status|version|snapshot)|phase\\.(id|source|family|policy|applied)))");
    private static final java.util.regex.Pattern ARCHIVE_KEYS=java.util.regex.Pattern.compile(
        "project\\.properties|images/\\d{5}\\.tif|rois/\\d{5}/\\d{5}\\.roi|images/|rois/|rois/\\d{5}/");

    static void checkStructure(Properties p)throws IOException{
        FileContract.requireKnown(p,HEADER_KEYS,"project.properties");
        if(!"morfometria-espermatica".equals(p.getProperty("format"))||!"1".equals(p.getProperty("version","1"))
            ||!p.containsKey("jobs"))throw FileContract.incompatible("project.properties");
        if(!MeasurementPhase.POLICY.equals(p.getProperty("project.phase.policy",MeasurementPhase.POLICY)))
            throw FileContract.incompatible("project.phase.policy");
    }

    static void checkEntries(ZipFile z,Properties p)throws IOException{
        int jobs=integer(p,"jobs",0);
        if(jobs<1||jobs>10000)throw FileContract.incompatible("jobs");
        boolean state=Boolean.parseBoolean(p.getProperty("stateOnly","false"));
        for(String key:p.stringPropertyNames())if(key.startsWith("job.")){
            int end=key.indexOf('.',4),job=Integer.parseInt(key.substring(4,end));
            if(job>=jobs)throw FileContract.incompatible(key);
            if(key.startsWith("entry.",end+1)){
                int entryStart=end+7, entryEnd=key.indexOf('.',entryStart);
                if(Integer.parseInt(key.substring(entryStart,entryEnd))>=integer(p,key.substring(0,end+1)+"entries",0))
                    throw FileContract.incompatible(key);
            }
        }
        Set<String> names=new HashSet<>();
        Enumeration<? extends ZipEntry> entries=z.entries();
        while(entries.hasMoreElements()){
            String name=entries.nextElement().getName();
            if(!ARCHIVE_KEYS.matcher(name).matches()||!names.add(name))throw FileContract.incompatible(name);
            if(name.startsWith("images/")&&name.endsWith(".tif")){
                if(state||Integer.parseInt(name.substring(7,12))>=jobs)throw FileContract.incompatible(name);
            }else if(name.startsWith("rois/")&&name.endsWith(".roi")){
                int slot=Integer.parseInt(name.substring(5,10));
                int entry=Integer.parseInt(name.substring(11,16));
                if(slot>=jobs||entry>=integer(p,"job."+slot+".entries",0))throw FileContract.incompatible(name);
            }
        }
    }

    static String imageKey(int i){return String.format(Locale.ROOT,"images/%05d.tif",i);}
    static String roiKey(int i,int j){return String.format(Locale.ROOT,"rois/%05d/%05d.roi",i,j);}
    static void put(ZipOutputStream z,String n,byte[] b)throws IOException{z.putNextEntry(new ZipEntry(n));z.write(b);z.closeEntry();}
    static byte[] bytes(ZipFile z,String n,long limit)throws IOException{
        ZipEntry e=z.getEntry(n);if(e==null)throw new IOException(UiText.get("Item ausente no projeto: ")+n);
        if(e.getSize()<0||e.getSize()>limit)throw new IOException(UiText.get("Entrada do projeto excede o tamanho permitido: ")+n);
        try(InputStream in=z.getInputStream(e);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[32768];int k;long total=0;
            while((k=in.read(b))!=-1){total+=k;if(total>limit)throw new IOException(UiText.get("Entrada do projeto excede o tamanho permitido: ")+n);out.write(b,0,k);}
            return out.toByteArray();
        }
    }
    static void validateArchive(File file)throws IOException{
        if(!file.isFile()||file.length()>MAX_PROJECT_FILE_BYTES)throw new IOException(UiText.get("Arquivo de projeto excede o tamanho permitido."));
        try(ZipFile zip=new ZipFile(file)){
            Enumeration<? extends ZipEntry> entries=zip.entries();int count=0;long expanded=0;
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();
                if(++count>MAX_ARCHIVE_ENTRIES)throw new IOException(UiText.get("O projeto contém entradas demais."));
                long size=entry.getSize();
                if(size<0)throw new IOException(UiText.get("O projeto contém uma entrada de tamanho desconhecido: ")+entry.getName());
                if(entry.getName().startsWith("images/")&&size>MAX_IMAGE_ENTRY_BYTES)throw new IOException(UiText.get("Uma imagem incorporada excede o tamanho permitido."));
                if(entry.getName().startsWith("rois/")&&size>MAX_ROI_ENTRY_BYTES)throw new IOException(UiText.get("Um contorno salvo excede o tamanho permitido."));
                if(entry.getName().equals("project.properties")&&size>MAX_PROPERTIES_ENTRY_BYTES)throw new IOException(UiText.get("Os metadados do projeto excedem o tamanho permitido."));
                if(size>MAX_PROJECT_EXPANDED_BYTES-expanded)throw new IOException(UiText.get("O projeto descompactado excede o tamanho total permitido."));
                expanded+=size;
            }
        }
    }
    static void copyBounded(InputStream in,OutputStream out,long limit,String name)throws IOException{
        byte[] buffer=new byte[32768];int n;long total=0;
        while((n=in.read(buffer))!=-1){total+=n;if(total>limit)throw new IOException(UiText.get("Entrada do projeto excede o tamanho permitido: ")+name);out.write(buffer,0,n);}
    }
    static ReportCalibration.Evidence tiffCalibration(ZipFile zip,ZipEntry image){
        if(image==null)return null;
        try(InputStream input=zip.getInputStream(image)){
            FileInfo[] info=new TiffDecoder(input,image.getName()).getTiffInfo();
            if(info!=null&&info.length>0){
                FileInfo first=info[0];
                // Decode ImageJ's description as its opener does, including cm tags
                // used to store micrometre resolution. Ignore user conversion prefs.
                Properties description=new ij.io.FileOpener(first).decodeDescriptionString(first);
                String unit=first.unit==null||first.unit.isEmpty()?"pixel":first.unit;
                String yUnit=description==null?unit:description.getProperty("yunit",unit);
                return new ReportCalibration.Evidence(first.pixelWidth,first.pixelHeight,
                        unit,yUnit);
            }
        }catch(IOException|RuntimeException failure){/* unverified TIFF evidence */}
        return new ReportCalibration.Evidence(Double.NaN,Double.NaN,"");
    }

    static ImagePlus readImageEntry(ZipFile zip,String name,int expectedWidth,int expectedHeight)throws Exception{
        ZipEntry entry=zip.getEntry(name);
        if(entry==null)throw new IOException(UiText.get("Item ausente no projeto: ")+name);
        if(entry.getSize()<0||entry.getSize()>MAX_IMAGE_ENTRY_BYTES)throw new IOException(UiText.get("A imagem incorporada excede o tamanho permitido: ")+name);
        Path temp=Files.createTempFile("spermtracej-image-",".tif");
        try{
            try(InputStream in=zip.getInputStream(entry);OutputStream out=Files.newOutputStream(temp)){copyBounded(in,out,MAX_IMAGE_ENTRY_BYTES,name);}
            validateTiffDimensions(temp,expectedWidth,expectedHeight);
            ImagePlus image=new Opener().openImage(temp.toString());
            if(image==null)throw new IOException(UiText.get("Imagem corrompida: ")+name);
            return image;
        }finally{Files.deleteIfExists(temp);}
    }
    static ImagePlus readImageBytes(byte[] encoded,String name,int expectedWidth,int expectedHeight)throws Exception{
        if(encoded==null||encoded.length>MAX_IMAGE_ENTRY_BYTES)throw new IOException(UiText.get("A imagem incorporada excede o tamanho permitido: ")+name);
        Path temp=Files.createTempFile("spermtracej-image-",".tif");
        try{
            try(InputStream in=new ByteArrayInputStream(encoded);OutputStream out=Files.newOutputStream(temp)){copyBounded(in,out,MAX_IMAGE_ENTRY_BYTES,name);}
            validateTiffDimensions(temp,expectedWidth,expectedHeight);
            ImagePlus image=new Opener().openImage(temp.toString());
            if(image==null)throw new IOException(UiText.get("Imagem corrompida: ")+name);
            return image;
        }finally{Files.deleteIfExists(temp);}
    }
    private static void validateTiffDimensions(Path file,int expectedWidth,int expectedHeight)throws Exception{
        File path=file.toFile();FileInfo[] info=new TiffDecoder(path.getParent()+File.separator,path.getName()).getTiffInfo();
        if(info==null||info.length==0)throw new IOException(UiText.get("A imagem incorporada ao projeto não é um TIFF legível."));
        FileInfo first=info[0];long pixels=(long)first.width*(long)first.height;
        if(first.width<=0||first.height<=0||pixels>MAX_IMAGE_PIXELS)throw new IOException(UiText.get("As dimensões da imagem incorporada excedem o limite permitido."));
        if((expectedWidth>0&&first.width!=expectedWidth)||(expectedHeight>0&&first.height!=expectedHeight))throw new IOException(UiText.get("Dimensões divergentes no projeto"));
    }
    private static void writeImageEntry(ZipOutputStream zip,String name,ImagePlus image)throws Exception{
        Path temp=Files.createTempFile("spermtracej-save-",".tif");
        try{
            if(!new FileSaver(image).saveAsTiff(temp.toString()))throw new IOException(UiText.get("Falha ao incluir ")+name);
            if(Files.size(temp)>MAX_IMAGE_ENTRY_BYTES)throw new IOException(UiText.get("A imagem excede o tamanho permitido no projeto: ")+name);
            zip.putNextEntry(new ZipEntry(name));
            try(InputStream in=Files.newInputStream(temp)){copyBounded(in,zip,MAX_IMAGE_ENTRY_BYTES,name);}
            zip.closeEntry();
        }finally{Files.deleteIfExists(temp);}
    }
    static void set(Properties p,String k,Object v){if(v!=null)p.setProperty(k,String.valueOf(v));}
    static int integer(Properties p,String k,int fallback){return Integer.parseInt(p.getProperty(k,String.valueOf(fallback)));}
    static double number(Properties p,String k,double fallback){return Double.parseDouble(p.getProperty(k,String.valueOf(fallback)));}
    private static List<Sperm_Morphometry.Entry> entriesFor(Data data,Sperm_Morphometry.Job job){
        if(job.image!=null){
            List<Sperm_Morphometry.Entry> live=data.entries.get(job.image.getID());
            if(live!=null)return live;
        }
        return job.savedEntries==null?Collections.<Sperm_Morphometry.Entry>emptyList():job.savedEntries;
    }
    private static void writeEntry(Properties p,ZipOutputStream z,int i,int j,Sperm_Morphometry.Entry e)throws IOException{
        String q="job."+i+".entry."+j+".";
        set(p,q+"id",e.id);set(p,q+"status",e.status);set(p,q+"method",e.method);
        if(e.phase!=null)e.phase.store(p,q);
        set(p,q+"x",e.clickX);set(p,q+"y",e.clickY);set(p,q+"sensitivity",e.sensitivity);set(p,q+"profile.id",e.detectionProfileId);set(p,q+"profile.status",e.detectionProfileStatus);set(p,q+"profile.version",e.detectionProfileVersion);set(p,q+"profile.snapshot",e.detectionSnapshot);set(p,q+"geometry.strategy",e.geometry);
        if(e.width!=null)for(int a=0;a<4;a++)set(p,q+"width."+a,a<e.width.length?e.width[a]:Double.NaN);
        if(e.axis!=null){set(p,q+"axis",true);for(int a=0;a<4;a++)set(p,q+"axis."+a,a<e.axis.length?e.axis[a]:Double.NaN);}
        put(z,roiKey(i,j),RoiEncoder.saveAsByteArray(e.roi));
    }
    private static void writeHeader(Properties p,Data data,boolean stateOnly,File sourceProject){
        p.putAll(data.extensions);FileContract.stamp(p);
        set(p,"format","morfometria-espermatica");set(p,"version",1);set(p,"plugin","SpermTraceJ "+SpermPanel.RELEASE);
        set(p,"stateOnly",stateOnly);set(p,"sourceProject",sourceProject==null?null:sourceProject.getAbsolutePath());
        set(p,"recovery.session",data.recoverySession);
        set(p,"project.phase.policy",MeasurementPhase.POLICY);set(p,"project.phase.id",data.projectPhase);set(p,"project.treatment",data.projectTreatment);
        set(p,"project.species",data.species);set(p,"project.stain",data.stain);set(p,"project.profile.id",data.profileId);set(p,"project.profile.confirmed",data.profileUse);set(p,"project.profile.status",data.profileStatus);set(p,"project.profile.version",data.profileVersion);set(p,"project.profile.snapshot",data.profileSnapshot);set(p,"project.profile.species_component",data.speciesProfileId);set(p,"project.profile.stain_component",data.stainProfileId);set(p,"project.species.taxonomy.snapshot",data.taxonomySnapshot);
        set(p,"jobs",data.jobs.size());set(p,"index",data.index);set(p,"selected",data.selectedId);
        set(p,"shared",data.shared);set(p,"same",data.same);set(p,"reference.width",data.w);set(p,"reference.height",data.h);
    }
    private static void writeImageMetadata(Properties p,int i,Sperm_Morphometry.Job job,ImagePlus im,Data data,File sourceProject)throws Exception{
        String k="job."+i+".";String name=new File(job.path).getName();
        set(p,k+"phase.override",job.phaseOverride);set(p,k+"treatment.override",job.treatmentOverride);set(p,k+"color.mode",job.colorMode);for(int c=0;c<3;c++)set(p,k+"color."+c,job.colorValues[c]);set(p,k+"path",job.path);set(p,k+"name",name);
        int width=im!=null?im.getWidth():job.width,height=im!=null?im.getHeight():job.height;
        Calibration calibration=im!=null&&job.image!=null?im.getLocalCalibration():job.savedCalibration;
        if(calibration==null&&im!=null)calibration=im.getLocalCalibration();
        if(width>0)set(p,k+"width",width);if(height>0)set(p,k+"height",height);
        if(im!=null&&im.getProcessor()!=null&&!data.stateOnly){set(p,k+"rgb",im.getBitDepth()==24);set(p,k+"sha256",Sperm_Morphometry.pixelHash(im));}
        if(calibration!=null){set(p,k+"pixelWidth",calibration.pixelWidth);set(p,k+"pixelHeight",calibration.pixelHeight);set(p,k+"unit",calibration.getUnit());}
        else{set(p,k+"pixelWidth",1);set(p,k+"pixelHeight",1);set(p,k+"unit","pixel");}
        Double confirmed=im==null?null:data.confirmed.get(im.getID());
        if(confirmed==null)confirmed=job.confirmedScale;
        if(confirmed!=null)set(p,k+"confirmed",confirmed);
        if(job.individualScope!=null)job.individualScope.write(p,k,i);
        if(Double.isFinite(job.calibrationInput)){set(p,k+"calibration.input",job.calibrationInput);set(p,k+"calibration.unit",job.calibrationUnit);set(p,k+"calibration.um",job.calibrationUm);set(p,k+"calibration.pixels",job.calibrationPixels);set(p,k+"calibration.image",job.calibrationImageName);}
        set(p,k+"reviewed",job.reviewed);
        if(job.embeddedProject!=null&&job.embeddedEntry!=null){
            set(p,k+"source.project",job.embeddedProject.getAbsolutePath());set(p,k+"source.entry",job.embeddedEntry);
        }else if(sourceProject!=null){
            set(p,k+"source.project",sourceProject.getAbsolutePath());set(p,k+"source.entry",imageKey(i));
        }
    }
    private static void writeProperties(ZipOutputStream z,Properties p)throws IOException{
        ByteArrayOutputStream meta=new ByteArrayOutputStream();p.store(meta,"SpermTraceJ project");put(z,"project.properties",meta.toByteArray());
    }
    private static Properties destination(File file,boolean recovery)throws Exception{
        if(!file.exists())return null;
        validateArchive(file);
        try(ZipFile zip=new ZipFile(file)){
            Properties p=readProperties(zip);
            if(recovery!=Boolean.parseBoolean(p.getProperty("stateOnly")))throw FileContract.incompatible(file.getName());
            if(!recovery&&FileContract.legacy(p))throw FileContract.migrateCopy(file.getName());
            return p;
        }
    }
    static void checkTarget(File file,Data next)throws Exception{
        Properties previous=destination(file,false);
        if(previous!=null)FileContract.preserveDestination(previous,next.extensions,file.getName());
    }
    static boolean deletableRecovery(File file){return deletableRecovery(file,null);}
    static boolean deletableRecovery(File file,String session){
        if(!Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS))return false;
        try{
            Data state=loadState(file);
            return session==null||session.equals(state.recoverySession);
        }catch(Exception failure){return false;}
    }
    static void pruneCompatibleBackups(File folder,FilenameFilter filter,boolean recovery){
        File[] backups=folder.listFiles(filter);
        if(backups==null||backups.length<=5)return;
        Arrays.sort(backups,Comparator.comparingLong(File::lastModified).reversed());
        for(int i=5;i<backups.length&&!Thread.currentThread().isInterrupted();i++){
            File backup=backups[i];
            if(!Files.isRegularFile(backup.toPath(),LinkOption.NOFOLLOW_LINKS))continue;
            try{
                Data data=recovery?loadState(backup):load(backup);
                if(data.stateOnly==recovery&&data.extensions.isEmpty()&&!Thread.currentThread().isInterrupted())
                    Files.deleteIfExists(backup.toPath());
            }catch(Exception unknown){/* Preserve incompatible, unreadable or inaccessible backups. */}
        }
    }
    private static void writeAtomically(File file,Properties previous,boolean recovery,ArchiveWriter writer)throws Exception{
        FileContract.checkWriteInterrupted();
        File parent=file.getAbsoluteFile().getParentFile();if(!parent.exists()&&!parent.mkdirs())throw new IOException(UiText.get("Não foi possível criar a pasta"));
        File temp=File.createTempFile(".morfometria_",".tmp",parent);boolean moved=false;
        try{
            writer.write(temp);
            if(!Objects.equals(previous,destination(file,recovery)))throw FileContract.incompatible(file.getName());
            FileContract.checkWriteInterrupted();
            if(previous==null)Files.move(temp.toPath(),file.toPath());
            else Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            moved=true;
        }finally{if(!moved)temp.delete();}
    }
    private interface ArchiveWriter{void write(File file)throws Exception;}
    public static synchronized void save(File file,Data data)throws Exception{
        Properties previous=destination(file,false);
        if(previous!=null)FileContract.preserveDestination(previous,data.extensions,file.getName());
        writeAtomically(file,previous,false,temp->{
            try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))){
                Properties p=new Properties();writeHeader(p,data,false,null);
                for(int i=0;i<data.jobs.size();i++){
                    Sperm_Morphometry.Job job=data.jobs.get(i);ImagePlus im=job.image;boolean loadedHere=false;
                    try{
                        if(im==null){im=Sperm_Morphometry.loadJobImage(job);loadedHere=true;}
                        if(im==null||im.getProcessor()==null)throw new IOException(UiText.get("Não foi possível incluir a imagem ")+job.path);
                        writeImageMetadata(p,i,job,im,data,null);
                        String k="job."+i+".";p.setProperty(k+"opened",Boolean.toString(!loadedHere));
                        ImagePlus copy=new ImagePlus(new File(job.path).getName(),im.getProcessor().duplicate());
                        copy.setIgnoreGlobalCalibration(true);
                        Calibration tiff=im.getLocalCalibration().copy();
                        if(job.embeddedCalibration!=null)job.embeddedCalibration.applyTo(tiff);
                        copy.setCalibration(tiff);
                        try{writeImageEntry(z,imageKey(i),copy);}finally{copy.close();}
                        List<Sperm_Morphometry.Entry> list=entriesFor(data,job);set(p,k+"entries",list.size());
                        for(int j=0;j<list.size();j++)writeEntry(p,z,i,j,list.get(j));
                        job.width=im.getWidth();job.height=im.getHeight();
                        if(!loadedHere||job.savedCalibration==null)job.savedCalibration=im.getLocalCalibration().copy();
                    }finally{if(job.image==null&&loadedHere&&im!=null)im.close();}
                }
                writeProperties(z,p);
            }
            // Reopen the finished temporary archive with the production reader before publishing it.
            load(temp);
        });
    }
    /** Saves only project state and ROIs, leaving source image bytes untouched. */
    public static synchronized void saveState(File file,Data data,File sourceProject)throws Exception{
        Properties previous=destination(file,true);
        if(previous!=null)FileContract.preserveDestination(previous,data.extensions,file.getName());
        File folder=new File(file.getAbsoluteFile().getParentFile(),"recovery_backups");
        if(previous!=null){
            try{
                loadState(file);
                Files.createDirectories(folder.toPath());
                String stamp=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS",Locale.ROOT).format(new Date());
                FileContract.copyBackup(file.toPath(),new File(folder,"recovery_"+stamp+".morfstate").toPath());
            }catch(Exception ex){throw new IOException(UiText.get("Não foi possível preservar o último ponto válido de recuperação"),ex);}
        }
        writeAtomically(file,previous,true,temp->{
            try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))){
                Properties p=new Properties();writeHeader(p,data,true,sourceProject);
                for(int i=0;i<data.jobs.size();i++){
                    Sperm_Morphometry.Job job=data.jobs.get(i);ImagePlus im=job.image;
                    writeImageMetadata(p,i,job,im,data,sourceProject);String k="job."+i+".";
                    set(p,k+"opened",im!=null);List<Sperm_Morphometry.Entry> list=entriesFor(data,job);set(p,k+"entries",list.size());
                    for(int j=0;j<list.size();j++)writeEntry(p,z,i,j,list.get(j));
                }
                writeProperties(z,p);
            }
            Data validated=loadState(temp);
            if(validated.jobs.size()!=data.jobs.size())throw new IOException(UiText.get("Falha na validação do ponto de recuperação"));
        });
        if(previous!=null)pruneCompatibleBackups(folder,(dir,name)->name.startsWith("recovery_")&&name.endsWith(".morfstate"),true);
    }
    private static List<Sperm_Morphometry.Entry> readEntries(ZipFile z,Properties p,int i)throws Exception{
        String k="job."+i+".";int count=integer(p,k+"entries",0);if(count<0||count>MAX_ROIS_PER_IMAGE)throw new IOException(UiText.get("Quantidade de contornos inválida"));
        List<Sperm_Morphometry.Entry> list=new ArrayList<Sperm_Morphometry.Entry>();Set<Integer> ids=new HashSet<Integer>();
        for(int j=0;j<count;j++){
            String q=k+"entry."+j+".";RoiDecoder decoder=new RoiDecoder(bytes(z,roiKey(i,j),MAX_ROI_ENTRY_BYTES),"cabeca.roi");ij.gui.Roi roi=decoder.getRoi();
            if(roi==null||!roi.isArea())throw new IOException(UiText.get("Contorno inválido"));
            int id=integer(p,q+"id",j+1);if(!ids.add(id))throw new IOException(UiText.get("ID de cabeça duplicado"));
            Sperm_Morphometry.Entry e=new Sperm_Morphometry.Entry(roi,id,number(p,q+"x",0),number(p,q+"y",0));
            e.status=p.getProperty(q+"status","PENDENTE");
            if(!Arrays.asList("ACEITO","PENDENTE","DESCARTADO").contains(e.status))throw new IOException(UiText.get("Estado inválido"));
            e.phase=MeasurementPhase.read(p,q);e.method=p.getProperty(q+"method","clique_java_v1");e.sensitivity=number(p,q+"sensitivity",Double.NaN);e.detectionProfileId=p.getProperty(q+"profile.id","");e.detectionProfileStatus=p.getProperty(q+"profile.status","");e.detectionProfileVersion=integer(p,q+"profile.version",0);e.detectionSnapshot=p.getProperty(q+"profile.snapshot","");e.geometry=p.getProperty(q+"geometry.strategy","");
            e.axis=OutlineMeasurements.readGuide(p,q+"axis.",Boolean.parseBoolean(p.getProperty(q+"axis","false")));
            e.width=OutlineMeasurements.readGuide(p,q+"width.",OutlineMeasurements.hasWidth(p,q));
            list.add(e);
        }
        return list;
    }
    static Properties readProperties(ZipFile z)throws Exception{
        PortableProjects.checkRoot(z);
        Properties p=new Properties();p.load(new ByteArrayInputStream(bytes(z,"project.properties",MAX_PROPERTIES_ENTRY_BYTES)));
        checkStructure(p);checkEntries(z,p);
        return p;
    }
    public static Data load(File file)throws Exception{
        Data out=new Data();validateArchive(file);try(ZipFile z=new ZipFile(file)){
            Properties p=readProperties(z);
            if(Boolean.parseBoolean(p.getProperty("stateOnly","false")))return loadStateContents(z,p,file);
            out.extensions=FileContract.extensions(p);
            int n=integer(p,"jobs",0);if(n<1||n>10000)throw new IOException(UiText.get("Fila inválida no projeto"));
            out.index=integer(p,"index",0);if(out.index<0||out.index>=n)out.index=0;out.selectedId=integer(p,"selected",-1);
            out.same=Boolean.parseBoolean(p.getProperty("same","false"));if(p.containsKey("shared"))out.shared=ReportStats.number(p,"shared");
            out.projectPhase=p.getProperty("project.phase.id","");out.projectTreatment=p.getProperty("project.treatment","");out.treatmentRecorded=p.containsKey("project.treatment");out.species=p.getProperty("project.species",SpeciesSettings.REFERENCE_SPECIES);out.stain=p.getProperty("project.stain",SpeciesSettings.REFERENCE_STAIN);out.profileId=p.getProperty("project.profile.id",SpeciesSettings.DEFAULT_PROFILE);out.profileStatus=p.getProperty("project.profile.status",DetectionProfiles.IN_DEVELOPMENT);out.profileVersion=integer(p,"project.profile.version",1);out.profileUse=p.getProperty("project.profile.confirmed","");out.profileSnapshot=p.getProperty("project.profile.snapshot");out.speciesProfileId=p.getProperty("project.profile.species_component","species.sapajus-apella.v1");out.stainProfileId=p.getProperty("project.profile.stain_component","stain.eosina-nigrosina.v1");out.taxonomySnapshot=p.getProperty("project.species.taxonomy.snapshot","");
            out.w=integer(p,"reference.width",0);out.h=integer(p,"reference.height",0);
            long totalRois=0;
            for(int i=0;i<n;i++){
                String k="job."+i+".";Sperm_Morphometry.Job job=new Sperm_Morphometry.Job(p.getProperty(k+"path",p.getProperty(k+"name","imagem_"+i)));
                job.phaseOverride=p.getProperty(k+"phase.override");job.treatmentOverride=p.getProperty(k+"treatment.override");job.colorMode=p.getProperty(k+"color.mode","original");for(int c=0;c<3;c++)job.colorValues[c]=integer(p,k+"color."+c,0);job.reviewed=Boolean.parseBoolean(p.getProperty(k+"reviewed","false"));job.width=integer(p,k+"width",0);job.height=integer(p,k+"height",0);
                job.savedCalibration=ReportCalibration.manifestCalibration(p,k);
                if(p.containsKey(k+"confirmed"))job.confirmedScale=ReportStats.number(p,k+"confirmed");
                job.individualScope=ReportCalibration.ImageScope.read(p,k);
                job.calibrationInput=number(p,k+"calibration.input",Double.NaN);job.calibrationUnit=p.getProperty(k+"calibration.unit","");job.calibrationUm=number(p,k+"calibration.um",Double.NaN);job.calibrationPixels=number(p,k+"calibration.pixels",Double.NaN);job.calibrationImageName=p.getProperty(k+"calibration.image","");
                ImagePlus im=readImageEntry(z,imageKey(i),job.width,job.height);
                if(im==null)throw new IOException(UiText.get("Imagem corrompida: ")+job.path);
                if(im.getWidth()!=job.width||im.getHeight()!=job.height)throw new IOException(UiText.get("Dimensões divergentes no projeto"));
                if(p.containsKey(k+"sha256")&&!Sperm_Morphometry.pixelHash(im).equals(p.getProperty(k+"sha256")))throw new IOException(UiText.get("Pixels divergentes no projeto: ")+job.path);
                job.embeddedCalibration=tiffCalibration(z,z.getEntry(imageKey(i)));
                im.close();job.embeddedProject=file;job.embeddedEntry=imageKey(i);
                int count=integer(p,k+"entries",0);totalRois+=count;
                if(count<0||count>MAX_ROIS_PER_IMAGE||totalRois>MAX_ROIS_PER_PROJECT)throw new IOException(UiText.get("Quantidade de contornos inválida"));
                job.savedEntries=readEntries(z,p,i);out.jobs.add(job);
            }
        }return out;
    }
    public static Data loadStateContents(ZipFile z,Properties p,File stateFile)throws Exception{
        checkStructure(p);checkEntries(z,p);
        Data state=new Data();state.extensions=FileContract.extensions(p);state.stateOnly=true;state.recoverySession=p.getProperty("recovery.session");
        String base=p.getProperty("sourceProject");if(base!=null&&!base.trim().isEmpty())state.sourceProject=new File(base);
        int n=integer(p,"jobs",0);if(n<1||n>10000)throw new IOException(UiText.get("Fila inválida no salvamento automático"));
        state.index=integer(p,"index",0);if(state.index<0||state.index>=n)state.index=0;state.selectedId=integer(p,"selected",-1);
        state.same=Boolean.parseBoolean(p.getProperty("same","false"));if(p.containsKey("shared"))state.shared=ReportStats.number(p,"shared");
        state.projectPhase=p.getProperty("project.phase.id","");state.projectTreatment=p.getProperty("project.treatment","");state.treatmentRecorded=p.containsKey("project.treatment");state.species=p.getProperty("project.species",SpeciesSettings.REFERENCE_SPECIES);state.stain=p.getProperty("project.stain",SpeciesSettings.REFERENCE_STAIN);state.profileId=p.getProperty("project.profile.id",SpeciesSettings.DEFAULT_PROFILE);state.profileStatus=p.getProperty("project.profile.status",DetectionProfiles.IN_DEVELOPMENT);state.profileVersion=integer(p,"project.profile.version",1);state.profileUse=p.getProperty("project.profile.confirmed","");state.profileSnapshot=p.getProperty("project.profile.snapshot");state.speciesProfileId=p.getProperty("project.profile.species_component","species.sapajus-apella.v1");state.stainProfileId=p.getProperty("project.profile.stain_component","stain.eosina-nigrosina.v1");state.taxonomySnapshot=p.getProperty("project.species.taxonomy.snapshot","");
        state.w=integer(p,"reference.width",0);state.h=integer(p,"reference.height",0);
        long totalRois=0;
        for(int i=0;i<n;i++){
            String k="job."+i+".";Sperm_Morphometry.Job job=new Sperm_Morphometry.Job(p.getProperty(k+"path",p.getProperty(k+"name","imagem_"+i)));
            job.phaseOverride=p.getProperty(k+"phase.override");job.treatmentOverride=p.getProperty(k+"treatment.override");job.colorMode=p.getProperty(k+"color.mode","original");for(int c=0;c<3;c++)job.colorValues[c]=integer(p,k+"color."+c,0);job.reviewed=Boolean.parseBoolean(p.getProperty(k+"reviewed","false"));job.width=integer(p,k+"width",0);job.height=integer(p,k+"height",0);
            job.savedCalibration=ReportCalibration.manifestCalibration(p,k);
            if(p.containsKey(k+"confirmed"))job.confirmedScale=ReportStats.number(p,k+"confirmed");
                job.individualScope=ReportCalibration.ImageScope.read(p,k);
            job.calibrationInput=number(p,k+"calibration.input",Double.NaN);job.calibrationUnit=p.getProperty(k+"calibration.unit","");job.calibrationUm=number(p,k+"calibration.um",Double.NaN);job.calibrationPixels=number(p,k+"calibration.pixels",Double.NaN);job.calibrationImageName=p.getProperty(k+"calibration.image","");
            String source=p.getProperty(k+"source.project");String entry=p.getProperty(k+"source.entry");
            if(source!=null&&entry!=null){job.embeddedProject=new File(source);job.embeddedEntry=entry;}
            int count=integer(p,k+"entries",0);totalRois+=count;
            if(count<0||count>MAX_ROIS_PER_IMAGE||totalRois>MAX_ROIS_PER_PROJECT)throw new IOException(UiText.get("Quantidade de contornos inválida"));
            job.savedEntries=readEntries(z,p,i);state.jobs.add(job);
        }
        return state;
    }
    public static Data loadState(File file)throws Exception{
        validateArchive(file);try(ZipFile z=new ZipFile(file)){Properties p=readProperties(z);if(!Boolean.parseBoolean(p.getProperty("stateOnly","false")))throw new IOException(UiText.get("O arquivo não é um salvamento automático"));return loadStateContents(z,p,file);}
    }
    public static Data mergeState(Data base,Data state)throws IOException{
        if(base.jobs.size()!=state.jobs.size())throw new IOException(UiText.get("O salvamento automático não corresponde a este projeto."));
        for(String key:state.extensions.stringPropertyNames()){
            String value=state.extensions.getProperty(key);
            if(base.extensions.containsKey(key)&&!value.equals(base.extensions.getProperty(key)))throw FileContract.incompatible(key);
        }
        for(int i=0;i<base.jobs.size();i++){
            Sperm_Morphometry.Job original=base.jobs.get(i),saved=state.jobs.get(i);
            if(!new File(original.path).getName().equalsIgnoreCase(new File(saved.path).getName()))throw new IOException(UiText.get("A ordem de imagens do salvamento automático diverge do projeto."));
            boolean mismatch=original.individualScope!=null&&original.individualScope.wellFormed
                    &&saved.individualScope!=null&&saved.individualScope.wellFormed
                    &&!original.individualScope.imageId.equals(saved.individualScope.imageId);
            if(mismatch)throw new IOException(PortableProjects.t("A identidade da imagem recuperada diverge.",
                    "Recovered image identity differs."));
            if(original.individualScope!=null&&original.individualScope.attached(original.confirmedScale)&&saved.individualScope==null)
                throw new IOException(PortableProjects.t("A recuperação não conserva a exceção individual vigente.",
                    "The recovery file does not preserve the current individual exception."));
        }
        for(int i=0;i<base.jobs.size();i++){
            Sperm_Morphometry.Job original=base.jobs.get(i),saved=state.jobs.get(i);
            if(!state.treatmentRecorded)saved.treatmentOverride=original.treatmentOverride;
            saved.embeddedProject=original.embeddedProject;saved.embeddedEntry=original.embeddedEntry;
            if(saved.width<=0)saved.width=original.width;if(saved.height<=0)saved.height=original.height;
            if(saved.savedCalibration==null)saved.savedCalibration=original.savedCalibration;
            if(saved.confirmedScale==null&&saved.individualScope==null)saved.confirmedScale=original.confirmedScale;
            saved.embeddedCalibration=original.embeddedCalibration;
            // A state-only save can carry an explicit re-calibration while its
            // source TIFF still holds the previous calibration.
            if(saved.savedCalibration!=null&&saved.confirmedScale!=null
                    &&ReportCalibration.Evidence.of(saved.savedCalibration).agrees(saved.confirmedScale)
                    &&ReportCalibration.matches(saved.calibrationUm/saved.calibrationPixels,saved.confirmedScale)
                    &&(!ReportCalibration.matches(original.calibrationUm/original.calibrationPixels,saved.confirmedScale)
                       ||!saved.calibrationUnit.equals(original.calibrationUnit)
                       ||(saved.individualScope!=null&&saved.individualScope.attached(saved.confirmedScale)
                           &&(original.individualScope==null||!saved.individualScope.confirmationId.equals(original.individualScope.confirmationId)))))
                saved.embeddedCalibration=ReportCalibration.Evidence.of(saved.savedCalibration);
            base.jobs.set(i,saved);
        }
        base.extensions.putAll(state.extensions);
        if(state.treatmentRecorded){base.projectTreatment=state.projectTreatment;base.treatmentRecorded=true;}
        base.projectPhase=state.projectPhase;base.species=state.species;base.stain=state.stain;base.profileId=state.profileId;base.profileUse=state.profileUse;base.profileStatus=state.profileStatus;base.profileVersion=state.profileVersion;base.profileSnapshot=state.profileSnapshot;base.speciesProfileId=state.speciesProfileId;base.stainProfileId=state.stainProfileId;base.index=state.index;base.selectedId=state.selectedId;base.same=state.same;base.shared=state.shared;base.w=state.w;base.h=state.h;base.recoverySession=state.recoverySession;
        return base;
    }
}

