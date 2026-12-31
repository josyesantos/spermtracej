package spermtracej.v088test;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.math.BigDecimal;
import java.util.*;
import static spermtracej.v088test.PortableProjects.t;

/** Each committed revision is a separate immutable local file. */
final class ReferenceStore {
    static final String[] measures={"area.um2","perimeter.um","length.um","width.um"};
    static final String[] stats={"mean","sd","min","max","n"};
    final Path directory=Paths.get(System.getProperty("user.home"),".sperm-morphometry","references");
    static final class Revision {
        final UUID id;
        final int version;
        final Properties data;
        Revision(UUID id,int version,Properties data){this.id=id;this.version=version;this.data=data;}
        public String toString(){
            StringJoiner label=new StringJoiner(" · ");
            for(String k:new String[]{"species","stain","name","phase","authors","year"}) {
                String s=data.getProperty(k,"");if(!s.isEmpty())label.add("stain".equals(k)?CatalogLabels.display(7,s,UiText.english):s);
            }
            return label.add("v"+version).add(id.toString().substring(0,8)).toString();
        }
    }
    static Properties checked(Properties input){
        Properties p=new Properties();p.putAll(input);
        for(String k:new String[]{"name","species"})if(p.getProperty(k,"").trim().isEmpty())
            throw new IllegalArgumentException(t("Informe nome e espécie.","Enter a name and species."));
        for(String m:measures){
            BigDecimal[] nums=new BigDecimal[stats.length];
            for(int i=0;i<stats.length;i++){
                String key=m+"."+stats[i],raw=p.getProperty(key,"").trim().replace(',','.');
                if(raw.isEmpty()){p.remove(key);continue;}
                try{
                    BigDecimal v=new BigDecimal(raw);
                    if(v.signum()<0 || (i!=1 && v.signum()==0) || (i==4 && v.stripTrailingZeros().scale()>0))
                        throw new NumberFormatException();
                    nums[i]=v;p.setProperty(key,v.toString());
                }catch(NumberFormatException ex){throw new IllegalArgumentException(t("Valor inválido em ","Invalid value for ")+key);}
            }
            if(greater(nums[2],nums[3])||greater(nums[2],nums[0])||greater(nums[0],nums[3]))
                throw new IllegalArgumentException(t("Confira média, mínimo e máximo de ","Check mean, minimum and maximum for ")+m);
        }
        return p;
    }
    private static boolean greater(BigDecimal a,BigDecimal b){return a!=null&&b!=null&&a.compareTo(b)>0;}
    static String checksum(Properties p)throws IOException{
        try{return ReportCollection.checksum(p);}catch(Exception ex){throw new IOException(ex);}
    }
    List<Revision> all() throws IOException {
        List<Revision> out=new ArrayList<>();
        if(Files.notExists(directory))return out;
        try(DirectoryStream<Path> files=Files.newDirectoryStream(directory,"*.properties")){
            for(Path file:files){
                if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException(t("Revisão não verificável: ","Unverifiable revision: ")+file);
                Properties p=new Properties();
                try(InputStream in=Files.newInputStream(file)){
                    p.load(in);
                    FileContract.requireSupported(p,file.getFileName().toString());
                    if(!checksum(p).equals(p.getProperty("integrity.sha256")))throw new IllegalArgumentException("checksum");
                    if(!"1".equals(p.getProperty("schema")))throw new IllegalArgumentException("schema");
                    UUID id=UUID.fromString(p.getProperty("id",""));int v=Integer.parseInt(p.getProperty("version",""));
                    if(v<1||!file.getFileName().toString().equals(id+"."+v+".properties"))throw new IllegalArgumentException("id");
                    out.add(new Revision(id,v,checked(p)));
                }catch(IllegalArgumentException ex){throw new IOException(t("Revisão inválida: ","Invalid revision: ")+file,ex);}
            }
        }
        out.sort(Comparator.comparing((Revision r)->r.data.getProperty("name")).thenComparing(r->r.id).thenComparing((Revision r)->r.version,Comparator.reverseOrder()));
        return out;
    }
    List<Revision> current()throws IOException{
        Map<UUID,Revision> latest=new HashMap<>();Map<UUID,Integer> counts=new HashMap<>();
        for(Revision r:all()){
            counts.merge(r.id,1,Integer::sum);
            if(!latest.containsKey(r.id)||latest.get(r.id).version<r.version)latest.put(r.id,r);
        }
        List<Revision> rows=new ArrayList<>(latest.values());
        for(Revision r:rows)if(r.version!=counts.get(r.id))throw new IOException(t("Histórico incompleto: ","Incomplete history: ")+r.id);
        rows.sort(Comparator.comparing((Revision r)->r.data.getProperty("name")).thenComparing(r->r.id));
        return rows;
    }
    interface Locked<T> { T run() throws IOException; }
    <T> T locked(Locked<T> action) throws IOException {
        synchronized(ReferenceStore.class){
            Files.createDirectories(directory);
            try(FileChannel mutex=FileChannel.open(directory.resolve("write.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
                FileLock lock=mutex.lock()){
                return action.run();
            }
        }
    }
    Path path(Revision r){return directory.resolve(r.id+"."+r.version+".properties");}

    void requireCurrent(Revision expected) throws IOException {
        for(Revision r:all())if(r.id.equals(expected.id)&&r.version==expected.version&&r.data.equals(expected.data))return;
        throw new IOException(t("A revisão mudou ou está ausente. Reabra a biblioteca.","The revision changed or is missing. Reopen the library."));
    }
    void writeNew(Revision r) throws IOException {
        Path dest=path(r);
        if(!Files.notExists(dest,LinkOption.NOFOLLOW_LINKS))throw new IOException(t("A versão de destino já existe.","The target revision already exists."));
        Path tmp=Files.createTempFile(directory,"revision-",".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp.toFile())){r.data.store(out,"SpermTraceJ");out.getFD().sync();}
            Files.move(tmp,dest,StandardCopyOption.ATOMIC_MOVE);
        }finally{Files.deleteIfExists(tmp);}
    }
    Revision save(Revision parent,boolean duplicate,Properties input)throws IOException{
        Properties p=checked(input);
        FileContract.requireSupported(p,"reference");
        return locked(()->{
            all();
            if(parent!=null){
                requireCurrent(parent);
                if(!duplicate)for(Revision latest:current())if(latest.id.equals(parent.id)&&latest.version!=parent.version)
                    throw new IOException(t("Revisão antiga. Consulte ou duplique.","Older revision. View or duplicate."));
            }
            UUID id=parent==null||duplicate?UUID.randomUUID():parent.id;
            int v=parent==null||duplicate?1:Math.addExact(parent.version,1);
            p.setProperty("id",id.toString());p.setProperty("version",String.valueOf(v));p.setProperty("schema","1");
            if(parent!=null && duplicate)p.setProperty("copied.from",parent.id+"@"+parent.version);
            p.setProperty("saved.utc",java.time.Instant.now().toString());
            FileContract.stamp(p);
            p.setProperty("integrity.sha256",checksum(p));
            Revision r=new Revision(id,v,p);writeNew(r);return r;
        });
    }
    void remove(Revision target)throws IOException{
        locked(()->{
            requireCurrent(target);
            String key=target.id+"@"+target.version;
            if(new DetectionProfiles().trail.protects(key))throw new IOException(t("Revisão protegida pelo histórico de perfis.","Revision protected by profile history."));
            for(Revision r:all()){
                if((target.id.equals(r.id)&&r.version>target.version)||key.equals(r.data.getProperty("copied.from")))
                    throw new IOException(t("Revisão dependente: ","Dependent revision: ")+r+" · "+r.id);
            }
            Path folder=directory.resolve("comparisons");
            if(Files.isSymbolicLink(folder))throw new IOException(t("Pasta de comparações vinculada: ","Linked comparisons folder: ")+folder);
            if(!Files.notExists(folder))try(DirectoryStream<Path> receipts=Files.newDirectoryStream(folder,"*.properties")){
                for(Path file:receipts){
                    if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException(t("Comparação não verificável: ","Unverifiable comparison: ")+file);
                    Properties p=new Properties();
                    try(InputStream in=Files.newInputStream(file)){p.load(in);}
                    FileContract.requireSupported(p,file.getFileName().toString());
                    if(!"1".equals(p.getProperty("schema"))||!checksum(p).equals(p.getProperty("integrity.sha256"))
                       ||Integer.parseInt(p.getProperty("reference.version","0"))<1)
                        throw new IOException(t("Registro de comparação não verificável: ","Unverifiable comparison record: ")+file.getFileName());
                    if(target.id.equals(UUID.fromString(p.getProperty("reference.id","")))&&target.version==Integer.parseInt(p.getProperty("reference.version")))
                        throw new IOException(t("Revisão usada na comparação: ","Revision used in comparison: ")+file.getFileName());
                }
            }
            Files.delete(path(target));return null;
        });
    }
}
