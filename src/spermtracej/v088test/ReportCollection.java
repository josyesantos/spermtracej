package spermtracej.v088test;

import ij.gui.Roi;
import ij.io.RoiDecoder;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.*;

import static spermtracej.v088test.PortableProjects.t;

/** Read-only index. Cell keys are scoped to source, image index and entry index. */
final class ReportCollection {
    static final int TREATMENT=3, PHASE=4;
    static boolean importedField(int i){return i==TREATMENT||i==PHASE;}
    static final String[] fields={"species","animal","group","treatment","phase","date","ejaculate","stain","profile","morphotype"};
    final Set<String> intentional=new TreeSet<>();
    final List<Source> sources=new ArrayList<>();
    final List<String> phases=new ArrayList<>();
    static final String[] phasePT={"In natura","Inicial","Pós-diluição","Pós-resfriamento","Pré-congelamento","Pós-congelamento","Pós-descongelamento"};
    static final String[] phaseEN={"Fresh (in natura)","Initial","Post-dilution","Post-cooling","Pre-freezing","Post-freezing","Post-thaw"};
    // Only choices made with the preset picker receive these reserved identifiers.
    static final String[] phaseIDs={"fresh","initial","post-dilution","post-cooling","pre-freezing","post-freezing","post-thaw"};
    static final String phasePrefix="\u0001stj.phase/";
    static final String BASELINE_TREATMENT="\u0001stj.baseline/shared";
    static String phaseLabel(String raw){
        for(int i=0;i<phaseIDs.length;i++)if((phasePrefix+phaseIDs[i]).equals(raw))return (UiText.english?phaseEN:phasePT)[i];
        return raw;
    }
    final AnalysisPlan.Settings analysis=new AnalysisPlan.Settings();
    int row=3,column=4;
    static class Source {
        File file; long size,modified; String fingerprint; Properties original; String[] defaults=new String[fields.length];
        final Set<Integer> legacyBlank=new HashSet<>();
        boolean included=true; final Set<String> blockedFolders=new TreeSet<>();
        /** Explicit, project-scoped shared-baseline classification by folder. */
        final Map<String,Boolean> baselineFolders=new TreeMap<>();
        String[] initial; String directoryRoot="";
        final Map<String,String[]> recursive=new TreeMap<>(),direct=new TreeMap<>();
        List<Photo> photos=new ArrayList<>();
        public String toString(){return file.getName();}
    }
    static class Photo {
        Source source; int index; String name,key; double scale; boolean included=true;
        Map<Integer,ReportStats.Cell> measured=new HashMap<>();
        Map<Integer,Integer> accepted=new LinkedHashMap<>(); Set<Integer> excluded=new HashSet<>();
        String directory="",path="",embeddedSignature="";ReportCalibration origin=ReportCalibration.MISSING;ReportCalibration.Decision calibration;
        String[] overrides=new String[fields.length];
        final String[] imported=new String[fields.length];
        final String[] importedOrigins=new String[fields.length];
        String unrecognizedPhase="";

        String origin(int i){
            if(overrides[i]!=null)return PortableProjects.t("Coleção: imagem","Collection: image");
            String dir=inheritedFolder(i);
            if(dir!=null)return PortableProjects.t("Coleção: pasta ","Collection: folder ")+dir;
            if(source.defaults[i]!=null){
                if(source.legacyBlank.contains(i))return PortableProjects.t(
                    "Coleção antiga: vazio a conferir","Legacy collection: blank needs review");
                return PortableProjects.t("Coleção: projeto","Collection: project");
            }
            return importedOrigin(i);
        }
        String importedOrigin(int i){
            String code=importedOrigins[i];
            if("project".equals(code))return PortableProjects.t("Projeto de origem","Source project");
            if("image".equals(code))return PortableProjects.t("Imagem do projeto de origem","Source project image");
            if("image-empty".equals(code))return PortableProjects.t("Imagem de origem: ausência explícita","Source image: explicitly unset");
            if("phase-unknown".equals(code))return PortableProjects.t("Fase de origem desconhecida: ","Unknown source stage: ")+unrecognizedPhase;
            return PortableProjects.t("Não informado","Unspecified");
        }
        String proposalPhase(int entry){
            String id=source.original.getProperty("job."+index+".entry."+entry+".phase.id");
            return id==null?"":MeasurementPhase.label(id);
        }
        /** Optional image exception; null inherits the nearest folder rule. */
        Boolean baselineOverride;
        String relativePath(){
            String root=source.directoryRoot,normalized=path.replace((char)92,'/');
            if(directory.isEmpty())return "";
            return !root.isEmpty() && normalized.startsWith(root+"/")?normalized.substring(root.length()+1):normalized;
        }
        String inheritedFolder(int i){
            String dir=directory;if(dir.isEmpty())return null;
            if(has(source.direct,dir,i))return dir;
            while(!dir.isEmpty()){if(has(source.recursive,dir,i))return dir;dir=parent(dir);}
            return null;
        }
        static boolean has(Map<String,String[]> map,String key,int i){return map.containsKey(key)&&map.get(key)[i]!=null;}

        String value(int i){String raw=rawValue(i);return i==4?phaseLabel(raw):raw;}
        String rawValue(int i){String v=overrides[i];if(v!=null)return v;
            String dir=inheritedFolder(i);if(dir==null)return source.defaults[i]!=null?source.defaults[i]:Objects.toString(imported[i],"");
            return dir.equals(directory)&&has(source.direct,dir,i)?source.direct.get(dir)[i]:source.recursive.get(dir)[i];}
        boolean baselineShared(){
            if(baselineOverride!=null)return baselineOverride;
            Boolean rule=baselineRule(directory);return Boolean.TRUE.equals(rule);
        }
        String baselineOrigin(){
            if(Boolean.TRUE.equals(baselineOverride))return UiText.english?"Selected image":"Imagem selecionada";
            if(baselineOverride!=null)return "";
            String dir=directory;
            while(!dir.isEmpty()){
                if(source.baselineFolders.containsKey(dir))return Boolean.TRUE.equals(source.baselineFolders.get(dir))?
                    (UiText.english?"Folder ":"Pasta ")+dir:"";
                dir=parent(dir);
            }
            return "";
        }
        Boolean baselineRule(String path){
            String dir=path;
            while(!dir.isEmpty()){
                if(source.baselineFolders.containsKey(dir))return source.baselineFolders.get(dir);
                String up=parent(dir);if(up.equals(dir))break;dir=up;
            }
            return null;
        }
        final Map<Integer,String> issues=new LinkedHashMap<>();
        final Map<Integer,Roi> contours=new LinkedHashMap<>();
        boolean eligible(){
            if(!included||!source.included)return false;
            String dir=directory;
            while(true){
                if(source.blockedFolders.contains(dir))return false;
                if(dir.isEmpty())return true;
                String parent=parent(dir);if(parent.equals(dir))return true;dir=parent;
            }
        }
        int cells(){return accepted.size()-excluded.size();}
    }
    static String parent(String path){int cut=path.lastIndexOf('/');return cut<0?"":cut==0&&path.length()>1?"/":path.substring(0,cut);}
    void resetSelection(){for(Source s:sources){s.included=true;s.blockedFolders.clear();}for(Photo p:photos()){p.included=true;p.excluded.clear();}}
    void resetMetadata(){for(Source s:sources){s.defaults=s.initial.clone();s.legacyBlank.clear();s.recursive.clear();s.direct.clear();s.baselineFolders.clear();for(Photo p:s.photos){Arrays.fill(p.overrides,null);p.baselineOverride=null;}}phases.clear();}
    static String digest(ZipFile z)throws Exception{
        MessageDigest md=MessageDigest.getInstance("SHA-256");
        List<String> records=new ArrayList<>();Enumeration<? extends ZipEntry> entries=z.entries();
        while(entries.hasMoreElements()){ZipEntry e=entries.nextElement();records.add(e.getName()+"\t"+e.getSize()+"\t"+e.getCrc()+"\n");}
        Collections.sort(records);for(String r:records)md.update(r.getBytes("UTF-8"));
        return Base64.getEncoder().encodeToString(md.digest());
    }
    Source add(File file)throws Exception{
        ProjetoSapajus.validateArchive(file);Source s=new Source();s.file=file.getCanonicalFile();s.size=file.length();s.modified=file.lastModified();
        try(ZipFile z=new ZipFile(file)){
            PortableProjects.checkRoot(z);
            s.fingerprint=digest(z);for(Source previous:sources)if(previous.file.equals(s.file)||previous.fingerprint.equals(s.fingerprint))throw new IOException("Duplicate / Duplicado: "+file.getName());
            Properties p=ProjetoSapajus.readProperties(z);s.original=p;
            PortableProjects.checkManifest(p);
            Arrays.fill(s.defaults,"");s.defaults[TREATMENT]=s.defaults[PHASE]=null;s.defaults[0]=p.getProperty("project.species","");s.defaults[7]=p.getProperty("project.stain","");s.defaults[8]=p.getProperty("project.profile.id","");
            String snapshot=p.getProperty("project.species.taxonomy.snapshot","");
            if(!snapshot.isEmpty()){Properties taxonomy=new Properties();taxonomy.load(new ByteArrayInputStream(Base64.getDecoder().decode(snapshot)));s.defaults[9]=taxonomy.getProperty("head.shape",taxonomy.getProperty("morphotypes",""));if(Boolean.parseBoolean(taxonomy.getProperty("head.filiform")))s.defaults[9]+=" / filiform";}
            int count=Integer.parseInt(p.getProperty("jobs"));if(count<0||count>100000)throw new IOException("Invalid image count");
            for(int i=0;i<count;i++){Photo im=new Photo();im.source=s;im.index=i;String k="job."+i+".";
                importConditions(im,p,k);
                im.name=p.getProperty(k+"name","Image "+(i+1));im.key=p.getProperty(k+"sha256","");ZipEntry image=z.getEntry(ProjetoSapajus.imageKey(i));
                if(image!=null&&image.getSize()>0&&image.getCrc()>=0)im.embeddedSignature=image.getSize()+"/"+image.getCrc();
                if(im.key.isEmpty())im.key=im.embeddedSignature.isEmpty()?s.fingerprint+"/"+i:im.embeddedSignature;
                // Inclusion is a decision attached to this source project. Image hashes
                // remain available for duplicate auditing, but must never transfer an
                // exclusion from a different project with the same folder or image.
                im.included=true;
                ReportCalibration.Evidence embedded=ProjetoSapajus.tiffCalibration(z,image);
                im.calibration=ReportCalibration.fromManifest(p,k,embedded);
                im.scale=im.calibration.scale;im.origin=im.calibration.origin;
                im.path=p.getProperty(k+"path","");im.directory=parent(im.path.replace((char)92,'/'));
                int n=Integer.parseInt(p.getProperty(k+"entries","0"));if(n<0||n>1000000)throw new IOException("Invalid cell count");
                for(int j=0;j<n;j++){String q=k+"entry."+j+".";if("ACEITO".equals(p.getProperty(q+"status"))){
                    int id=Integer.parseInt(p.getProperty(q+"id",""+(j+1)));im.accepted.put(j,id);
                    String roiPath=ProjetoSapajus.roiKey(i,j);
                    String reason=null;
                    if(z.getEntry(roiPath)==null)reason="ROI ausente / Missing ROI";
                    else try{
                        Roi roi=new RoiDecoder(ProjetoSapajus.bytes(z,roiPath,ProjetoSapajus.MAX_ROI_ENTRY_BYTES),"cell").getRoi();
                        if(roi!=null)im.contours.put(j,roi);
                        reason=ReportStats.geometryIssue(roi,p,k);
                        if(reason==null && !Double.isFinite(im.scale))reason="Calibração / Calibration: "+im.calibration.detail();
                        if(reason==null){
                            ReportStats.Cell cell=ReportStats.measure(im,j,id,roi,q);im.measured.put(j,cell);
                            if(!cell.complete())reason=cell.issue==null?"Medida ausente ou não positiva / Missing or non-positive measure":cell.issue;
                        }
                    }catch(IOException | RuntimeException invalid){
                        reason="Falha na leitura ou mensuração / ROI read or measurement error: "+invalid.getClass().getSimpleName();
                    }
                    if(reason!=null)im.issues.put(j,reason);
                }}s.photos.add(im);
            }
        }
        String common=null;for(Photo photo:s.photos)if(!photo.directory.isEmpty()){
            if(common==null)common=photo.directory;
            while(!common.isEmpty()&&!photo.directory.equals(common)&&!photo.directory.startsWith(common+"/"))common=parent(common);
        }
        s.directoryRoot=common==null?"":common;s.initial=s.defaults.clone();sources.add(s);return s;
    }
    private static void importConditions(Photo photo,Properties p,String key){
        MeasurementPhase phase=MeasurementPhase.resolve(p.getProperty("project.phase.id",""),p.getProperty(key+"phase.override"),false);
        if(MeasurementPhase.recognized(phase.id)){
            photo.imported[PHASE]=phasePrefix+phase.id;
            photo.importedOrigins[PHASE]=phase.source;
        }else if(!phase.id.isEmpty()){
            photo.unrecognizedPhase=phase.id;photo.importedOrigins[PHASE]="phase-unknown";
        }else if("image".equals(phase.source))photo.importedOrigins[PHASE]="image-empty";
        String imageTreatment=p.getProperty(key+"treatment.override");
        String treatment=imageTreatment==null?p.getProperty("project.treatment",""):imageTreatment;
        photo.imported[TREATMENT]=treatment;
        if(imageTreatment!=null)photo.importedOrigins[TREATMENT]=treatment.isEmpty()?"image-empty":"image";
        else if(!treatment.isEmpty())photo.importedOrigins[TREATMENT]="project";
    }
    List<Photo> photos(){List<Photo> all=new ArrayList<>();for(Source s:sources)all.addAll(s.photos);return all;}
    List<Photo> ordered(Source filter){
        List<Photo> out=new ArrayList<>();
        for(Source source:sources)if(filter==null||filter==source){
            List<Photo> sorted=new ArrayList<>(source.photos);
            sorted.sort((a,b)->Sperm_Morphometry.compareNaturalNames(a.name,b.name));out.addAll(sorted);
        }
        return out;
    }
    List<String> phaseOrder(){
        LinkedHashSet<String> order=new LinkedHashSet<>(phases);
        for(int i=0;i<phasePT.length;i++){
            order.add(phasePT[i]);order.add(phaseEN[i]);
        }
        for(Photo p:photos())if(!p.value(4).isEmpty())order.add(p.value(4));
        return new ArrayList<>(order);
    }
    Comparator<List<String>> groupOrder(){
        List<String> order=phaseOrder();
        return (a,b)->{for(int i=0;i<2;i++){
            String x=a.get(i),y=b.get(i);if(x.equals(y))continue;
            if(x.isEmpty()||y.isEmpty())return x.isEmpty()?1:-1;
            if((i==0?row:column)==4){int cmp=Integer.compare(order.indexOf(x),order.indexOf(y));if(cmp!=0)return cmp;}
            int cmp=Sperm_Morphometry.compareNaturalNames(x,y);if(cmp!=0)return cmp;
            return x.compareTo(y);
        }return 0;};
    }
    void include(Photo p,boolean enabled){p.included=enabled;}
    static class Count {int images,cells;Set<String> animals=new HashSet<>();Set<List<String>> samples=new HashSet<>();}
    Map<List<String>,Count> groups(){
        Map<List<String>,Count> result=new TreeMap<>(groupOrder());Set<String> rows=new TreeSet<>(),cols=new TreeSet<>();
        for(Photo p:photos())if(p.eligible()){String r=p.value(row),c=column<0?"":p.value(column);rows.add(r);cols.add(c);
            Count n=result.computeIfAbsent(Arrays.asList(r,c),k->new Count());n.images++;n.cells+=p.cells();
            if(p.cells()>0){if(!p.value(1).isEmpty())n.animals.add(p.value(1));if(!p.value(6).isEmpty())n.samples.add(ReportStats.sample(p));}}
        // Bound empty-cell expansion for high-cardinality variables.
        if((long)rows.size()*cols.size()<=10000)for(String r:rows)for(String c:cols)result.computeIfAbsent(Arrays.asList(r,c),k->new Count());
        return result;
    }
    static String checksum(Properties state)throws Exception{
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        java.nio.ByteBuffer length=java.nio.ByteBuffer.allocate(4);
        for(String key:new TreeSet<>(state.stringPropertyNames())){
            if("integrity.sha256".equals(key))continue;
            for(String item:new String[]{key,state.getProperty(key)}){
                byte[] bytes=item.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                length.putInt(0,bytes.length);digest.update(length.array());digest.update(bytes);
            }
        }
        return Base64.getEncoder().encodeToString(digest.digest());
    }
    private File readFrom;
    private Properties lastStored;
    private static final String FIELD_KEYS=String.join("|",fields)+"|phase\\.id";
    private static final java.util.regex.Pattern COLLECTION_KEYS=java.util.regex.Pattern.compile(
        "format|count|row|column|representative\\.method|analysis\\.(factors|unit)|phase\\.(count|\\d+)"
        +"|metadata\\.version|integrity\\.sha256|review\\.repeat\\.(count|\\d+)"
        +"|\\d+\\.(file|signature|enabled|blocked\\.(count|\\d+)|folders|metadata\\.legacy\\.(phase|treatment)"
        +"|folder\\.\\d+\\.(path|recursive|"+FIELD_KEYS+")|baseline\\.folder\\.(count|\\d+\\.(path|enabled))"
        +"|\\d+\\.(include|exclude\\.\\d+|baseline\\.shared|"+FIELD_KEYS+")|"+FIELD_KEYS+")");
    private static final Pattern SOURCE_KEY=Pattern.compile("(\\d+)\\.(.+)");
    private static final Pattern SERIES_KEY=Pattern.compile(
        "(phase|review\\.repeat|\\d+\\.(?:blocked|folder|baseline\\.folder))\\.(\\d+)(?:\\..+)?");
    private static final Pattern IMAGE_KEY=Pattern.compile("(\\d+)\\.(\\d+)\\.(.+)");
    private static final String EXCLUDE="exclude.";
    private static final int MAX_INDEX_COUNT=100_000;

    private static IOException orphan(String key){
        return new IOException(t("Índice ou vínculo inconsistente na coleção. Arquivo preservado: ",
            "Inconsistent index or link in collection. File preserved: ")+key);
    }
    private static int position(String text,String key)throws IOException{
        try{
            int n=Integer.parseInt(text);
            if(n>=0&&Integer.toString(n).equals(text))return n;
        }catch(NumberFormatException invalid){/* report the affected key */}
        throw orphan(key);
    }
    private static int count(Properties p,String key,String fallback)throws IOException{
        int n=position(p.getProperty(key,fallback),key);
        if(n>MAX_INDEX_COUNT)throw orphan(key);
        return n;
    }
    private static String required(Properties state,String key)throws IOException{
        String value=state.getProperty(key);
        if(value==null)throw orphan(key);
        return value;
    }
    private static void validateSeries(Properties p,String prefix,String countKey)throws IOException{
        for(int i=0,n=count(p,countKey,"0");i<n;i++)required(p,prefix+i);
    }
    private static void validateStructure(Properties p,String label)throws IOException{
        FileContract.requireKnown(p,COLLECTION_KEYS,label);
        if(!"morfcol-1".equals(p.getProperty("format"))||!"1".equals(p.getProperty("metadata.version","1")))
            throw FileContract.incompatible(label);
        int sources=count(p,"count","-1");
        for(String key:p.stringPropertyNames()){
            Matcher source=SOURCE_KEY.matcher(key);
            if(source.matches()&&position(source.group(1),key)>=sources)throw orphan(key);
            Matcher series=SERIES_KEY.matcher(key);
            if(series.matches()){
                String prefix=series.group(1);
                String limit=prefix.endsWith(".folder")&&!prefix.endsWith(".baseline.folder")?prefix+"s":prefix+".count";
                if(position(series.group(2),key)>=count(p,limit,"0"))throw orphan(key);
            }
            if(key.endsWith(".phase.id")&&!key.startsWith("extension.")){
                String display=required(p,key.substring(0,key.length()-3));
                int phase=Arrays.asList(phaseIDs).indexOf(p.getProperty(key));
                if(phase<0||!phasePT[phase].equals(display))throw orphan(key);
            }
        }
        validateSeries(p,"phase.","phase.count");
        validateSeries(p,"review.repeat.","review.repeat.count");
        for(int i=0;i<sources;i++){
            String source=i+".";
            if(required(p,source+"file").isEmpty()||required(p,source+"signature").isEmpty())throw orphan(source);
            validateSeries(p,source+"blocked.",source+"blocked.count");
            Set<List<String>> paths=new HashSet<>();
            for(int d=0,n=count(p,source+"folders","0");d<n;d++){
                String prefix=source+"folder."+d+".";
                String path=required(p,prefix+"path");
                String recursive=Boolean.toString(Boolean.parseBoolean(p.getProperty(prefix+"recursive")));
                if(path.isEmpty()||!paths.add(Arrays.asList(path,recursive)))throw orphan(prefix+"path");
            }
            Set<String> baselines=new HashSet<>();
            for(int d=0,n=count(p,source+"baseline.folder.count","0");d<n;d++){
                String key=source+"baseline.folder."+d+".path";
                String path=required(p,key);
                if(path.isEmpty()||!baselines.add(path))throw orphan(key);
            }
        }
    }

    static Map<Integer,List<String>> indexedPhotos(Properties state)throws IOException{
        Map<Integer,List<String>> grouped=new HashMap<>();
        for(String key:state.stringPropertyNames()){
            Matcher image=IMAGE_KEY.matcher(key);
            if(image.matches()){
                position(image.group(2),key);
                if(image.group(3).startsWith(EXCLUDE))position(image.group(3).substring(EXCLUDE.length()),key);
                grouped.computeIfAbsent(position(image.group(1),key),k->new ArrayList<>()).add(key);
            }
        }
        return grouped;
    }

    static void validatePhotoLinks(List<String> keys,Properties project)throws IOException{
        if(keys==null)return;
        int jobs=count(project,"jobs","-1");
        for(String key:keys){
            Matcher image=IMAGE_KEY.matcher(key);
            if(!image.matches())throw orphan(key);
            String slot=image.group(2),field=image.group(3);
            if(position(slot,key)>=jobs)throw orphan(key);
            if(field.startsWith(EXCLUDE)){
                String entry=field.substring(EXCLUDE.length()),prefix="job."+slot+".";
                if(position(entry,key)>=count(project,prefix+"entries","0")
                    ||!"ACEITO".equals(project.getProperty(prefix+"entry."+entry+".status")))throw orphan(key);
            }
        }
    }

    static void validatePhotoLinks(List<String> keys,File file,String signature)throws Exception{
        if(keys==null)return;
        ProjetoSapajus.validateArchive(file);
        try(ZipFile zip=new ZipFile(file)){
            Properties project=ProjetoSapajus.readProperties(zip);
            PortableProjects.checkManifest(project);
            if(!digest(zip).equals(signature))throw new IOException(CollectionRecovery.mismatch());
            validatePhotoLinks(keys,project);
        }
    }
    // Keep a human-readable value for releases that predate stable phase identifiers.
    static void putField(Properties properties,String prefix,int index,String value){
        if(value==null)return;
        if(index==4){
            for(int i=0;i<phaseIDs.length;i++)if((phasePrefix+phaseIDs[i]).equals(value)){
                properties.setProperty(prefix+"phase.id",phaseIDs[i]);value=phasePT[i];break;
            }
        }
        properties.setProperty(prefix+fields[index],value);
    }
    static String getField(Properties properties,String prefix,int index,String fallback){
        String value=properties.getProperty(prefix+fields[index],fallback);
        if(index==4){
            String id=properties.getProperty(prefix+"phase.id");
            for(int i=0;i<phaseIDs.length;i++)if(phaseIDs[i].equals(id)&&phasePT[i].equals(value))return phasePrefix+id;
        }
        return value;
    }
    void save(File f)throws Exception{
        if(!f.getName().toLowerCase(Locale.ROOT).endsWith(".morfcol"))throw new IOException("Expected .morfcol");
        Properties p=lastStored==null?new Properties():FileContract.extensions(lastStored);FileContract.stamp(p);p.setProperty("metadata.version","1");p.setProperty("format","morfcol-1");p.setProperty("count",""+sources.size());p.setProperty("row",""+row);p.setProperty("column",""+column);
        p.setProperty("representative.method",ReportStats.METHOD);
        List<String> factors=new ArrayList<>();for(int i:analysis.factors)factors.add(fields[i]);
        p.setProperty("analysis.factors",String.join(",",factors));p.setProperty("analysis.unit",analysis.unit.name());
        p.setProperty("phase.count",""+phases.size());for(int i=0;i<phases.size();i++)p.setProperty("phase."+i,phases.get(i));
        for(int i=0;i<sources.size();i++){Source s=sources.get(i);String k=i+".";p.setProperty(k+"file",s.file.toString());p.setProperty(k+"signature",s.fingerprint);
            p.setProperty(k+"enabled",Boolean.toString(s.included));
            int blocked=0;for(String folder:s.blockedFolders)p.setProperty(k+"blocked."+blocked++,folder);
            p.setProperty(k+"blocked.count",Integer.toString(blocked));
            for(int j=0;j<fields.length;j++)putField(p,k,j,s.defaults[j]);
            for(int field:s.legacyBlank)p.setProperty(k+"metadata.legacy."+fields[field],"true");
            int d=0;for(boolean recursive:new boolean[]{true,false})for(Map.Entry<String,String[]> rule:(recursive?s.recursive:s.direct).entrySet()){
                String pref=k+"folder."+d+++".";p.setProperty(pref+"path",rule.getKey());p.setProperty(pref+"recursive",""+recursive);
                for(int j=0;j<fields.length;j++)if(rule.getValue()[j]!=null)putField(p,pref,j,rule.getValue()[j]);}
            p.setProperty(k+"folders",Integer.toString(d));
            int basalFolder=0;for(Map.Entry<String,Boolean> rule:s.baselineFolders.entrySet()){
                String pref=k+"baseline.folder."+basalFolder+++".";p.setProperty(pref+"path",rule.getKey());p.setProperty(pref+"enabled",Boolean.toString(rule.getValue()));
            }
            p.setProperty(k+"baseline.folder.count",Integer.toString(basalFolder));
            for(Photo im:s.photos){String q=k+im.index+".";p.setProperty(q+"include",""+im.included);for(int x:im.excluded)p.setProperty(q+"exclude."+x,"1");
                if(im.baselineOverride!=null)p.setProperty(q+"baseline.shared",Boolean.toString(im.baselineOverride));
                for(int j=0;j<fields.length;j++)if(im.overrides[j]!=null)putField(p,q,j,im.overrides[j]);}}
        int repeat=0;for(String key:intentional)p.setProperty("review.repeat."+repeat++,key);
        p.setProperty("review.repeat.count",Integer.toString(repeat));
        Map<Integer,List<String>> imageKeys=indexedPhotos(p);
        for(int i=0;i<sources.size();i++)validatePhotoLinks(imageKeys.get(i),sources.get(i).original);
        p.setProperty("integrity.sha256",checksum(p));
        FileContract.checkWriteInterrupted();
        Path dest=f.toPath().toAbsolutePath(),tmp=Files.createTempFile(dest.getParent(),"morfcol",".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp.toFile())){
                p.store(out,"SpermTraceJ report collection");out.getFD().sync();
            }
            if(!p.equals(readCollection(tmp.toFile())))throw FileContract.incompatible(f.getName());
            File canonical=f.getCanonicalFile();
            synchronized(ReportCollection.class){
                boolean replacing=Files.exists(dest,LinkOption.NOFOLLOW_LINKS);
                Properties previous=replacing?readCollection(f):null;
                if(canonical.equals(readFrom)&&!Objects.equals(lastStored,previous))
                    throw new IOException(t("A coleção em disco mudou. Use Salvar como.","Collection changed on disk. Use Save as."));
                if(previous!=null){
                    if(FileContract.legacy(previous))throw FileContract.migrateCopy(f.getName());
                    if(!canonical.equals(readFrom)){
                        for(Map.Entry<Integer,List<String>> source:indexedPhotos(previous).entrySet()){
                            String key=source.getKey()+".";
                            validatePhotoLinks(source.getValue(),new File(previous.getProperty(key+"file")),previous.getProperty(key+"signature"));
                        }
                    }
                    FileContract.preserveDestination(previous,p,f.getName());
                    replaceWithBackup(tmp,dest,previous);
                }else{
                    FileContract.checkWriteInterrupted();
                    Files.move(tmp,dest);
                }
                readFrom=canonical;lastStored=p;
            }
        }finally{Files.deleteIfExists(tmp);}
    }

    static void replaceWithBackup(Path staged,Path destination,Properties previous)throws Exception{
        Path preferred=destination.resolveSibling(destination.getFileName()+".bak");
        Path backup=FileContract.copyBackup(destination,preferred);
        if(!previous.equals(readCollection(backup.toFile()))||!previous.equals(readCollection(destination.toFile())))
            throw FileContract.incompatible(destination.getFileName().toString());
        FileContract.checkWriteInterrupted();
        Files.move(staged,destination,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    interface Locate{File find(File missing);}
    interface LocateIdentity{File find(File missing,String signature)throws Exception;}
    boolean relocated;
    static ReportCollection load(File f,Locate locate)throws Exception{
        return loadPortable(f,(missing,signature)->locate.find(missing));
    }
    static Properties readCollection(File f)throws Exception{
        Properties p=new Properties();
        try(InputStream in=Files.newInputStream(f.toPath())){p.load(in);}
        catch(IllegalArgumentException invalid){throw FileContract.incompatible(f.getName());}
        validateStructure(p,f.getName());
        indexedPhotos(p);
        if(p.containsKey("integrity.sha256")&&!checksum(p).equals(p.getProperty("integrity.sha256")))
            throw new IOException("Coleção inconsistente. Confira a cópia .bak. / Collection integrity check failed. Check the .bak copy.");
        return p;
    }
    static ReportCollection loadPortable(File f,LocateIdentity locate)throws Exception{
        Properties p=readCollection(f);
        return restore(f,p,locate,null);
    }
    static ReportCollection restore(File f,Properties p,LocateIdentity locate,List<File> resolved)throws Exception{
        validateStructure(p,f.getName());
        Map<Integer,List<String>> imageKeys=indexedPhotos(p);
        ReportCollection collection=new ReportCollection();collection.row=Integer.parseInt(p.getProperty("row"));collection.column=Integer.parseInt(p.getProperty("column"));
        if(collection.row<0||collection.row>=fields.length||collection.column< -1||collection.column>=fields.length)throw new IOException("Invalid grouping");
        if(!ReportStats.METHOD.equals(p.getProperty("representative.method",ReportStats.METHOD)))throw new IOException("Unsupported representative criterion / Critério incompatível");
        if(p.containsKey("analysis.factors")){
            for(String name:p.getProperty("analysis.factors").split(","))if(!name.isEmpty()){
                int i=Arrays.asList(fields).indexOf(name);if(i<0||collection.analysis.factors.contains(i))throw new IOException("Invalid analysis factors");
                collection.analysis.factors.add(i);
            }
            collection.analysis.unit=AnalysisPlan.Unit.valueOf(p.getProperty("analysis.unit","CELL"));
        }else{
            collection.analysis.factors.add(collection.row);
            if(collection.column>=0&&collection.column!=collection.row)collection.analysis.factors.add(collection.column);
        }
        int phases=Integer.parseInt(p.getProperty("phase.count","0"));
        for(int i=0;i<phases;i++)collection.phases.add(p.getProperty("phase."+i));
        int n=Integer.parseInt(p.getProperty("count"));
        for(int i=0;i<n;i++){String k=i+".";File file=new File(p.getProperty(k+"file"));Source s=null;
            String expected=p.getProperty(k+"signature");
            if(resolved!=null){
                File chosen=resolved.get(i);
                collection.relocated|=!file.getCanonicalFile().equals(chosen.getCanonicalFile());file=chosen;
            }else{
                boolean matches=false;
                if(file.isFile()){
                    try{matches=PortableProjects.signature(file).equals(expected);}catch(IOException|IllegalArgumentException invalid){matches=false;}
                }
                if(!matches){
                    file=locate.find(file,expected);
                    if(file==null)throw new IOException(PortableProjects.t("Relocalização cancelada; coleção não aberta.","Relocation cancelled; collection not opened."));
                    collection.relocated=true;
                }
            }
            s=collection.add(file);
            if(!s.fingerprint.equals(expected))throw new IOException(CollectionRecovery.mismatch()+" "+file);
            validatePhotoLinks(imageKeys.get(i),s.original);
            for(int j=0;j<fields.length;j++)s.defaults[j]=getField(p,k,j,s.defaults[j]);
            for(int field:new int[]{TREATMENT,PHASE}){
                boolean legacyBlank=!p.containsKey("metadata.version")&&"".equals(s.defaults[field]);
                if(legacyBlank||Boolean.parseBoolean(p.getProperty(k+"metadata.legacy."+fields[field])))
                    s.legacyBlank.add(field);
            }
            s.included=Boolean.parseBoolean(p.getProperty(k+"enabled","true"));
            int blocked=Integer.parseInt(p.getProperty(k+"blocked.count","0"));
            for(int j=0;j<blocked;j++)s.blockedFolders.add(p.getProperty(k+"blocked."+j));
            int folders=Integer.parseInt(p.getProperty(k+"folders","0"));
            for(int d=0;d<folders;d++){String pref=k+"folder."+d+".";String[] values=new String[fields.length];for(int j=0;j<fields.length;j++)values[j]=getField(p,pref,j,null);
                (Boolean.parseBoolean(p.getProperty(pref+"recursive"))?s.recursive:s.direct).put(p.getProperty(pref+"path"),values);}
            int basalFolders=Integer.parseInt(p.getProperty(k+"baseline.folder.count","0"));
            for(int d=0;d<basalFolders;d++){String pref=k+"baseline.folder."+d+".";String path=p.getProperty(pref+"path");
                if(path==null||path.isEmpty()||s.baselineFolders.containsKey(path))throw new IOException("Invalid shared baseline folder");
                s.baselineFolders.put(path,Boolean.parseBoolean(p.getProperty(pref+"enabled","false")));}
            for(Photo im:s.photos){String q=k+im.index+".";im.included=Boolean.parseBoolean(p.getProperty(q+"include",Boolean.toString(im.included)));for(int x:im.accepted.keySet())if(p.containsKey(q+"exclude."+x))im.excluded.add(x);
                if(p.containsKey(q+"baseline.shared"))im.baselineOverride=Boolean.parseBoolean(p.getProperty(q+"baseline.shared"));
                for(int j=0;j<fields.length;j++)im.overrides[j]=getField(p,q,j,null);}}
        for(int r=0;r<Integer.parseInt(p.getProperty("review.repeat.count","0"));r++)collection.intentional.add(Objects.requireNonNull(p.getProperty("review.repeat."+r)));
        collection.readFrom=f.getCanonicalFile();collection.lastStored=p;return collection;
    }
}
