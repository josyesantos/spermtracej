package spermtracej.v088test;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.stream.*;
import java.util.zip.*;
import static spermtracej.v088test.PortableProjects.t;

/** Stages a complete export next to its destination. */
final class ExportTransaction {
    static final String MANIFEST="EXPORT_SHA256.txt";
    private ExportTransaction(){}
    interface Work {void run(File staged)throws Exception;}

    private static void checkCancelled()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())
            throw new InterruptedIOException(t("Exportação cancelada","Export cancelled"));
    }

    static void bundle(File destination,Work writer)throws Exception{
        Path target=destination.toPath().toAbsolutePath();
        boolean exists=Files.exists(target,LinkOption.NOFOLLOW_LINKS);
        if(exists&&(!Files.isDirectory(target,LinkOption.NOFOLLOW_LINKS)||!empty(target)))
            throw new IOException(t("A pasta de exportação precisa estar vazia.","The export directory must be empty."));
        Path stage=Files.createTempDirectory(target.getParent(),".spermtracej-export-");
        try{
            checkCancelled();writer.run(stage.toFile());checkCancelled();
            String manifest=manifest(stage,true);
            Files.write(stage.resolve(MANIFEST),manifest.getBytes(StandardCharsets.UTF_8),StandardOpenOption.CREATE_NEW);
            if(!manifest.equals(manifest(stage,false)))throw new IOException("Export manifest mismatch");
            checkCancelled();
            if(!exists){
                try{Files.move(stage,target,StandardCopyOption.ATOMIC_MOVE);return;}
                catch(AtomicMoveNotSupportedException unsupported){Files.createDirectory(target);}
            }
            if(!empty(target))throw new IOException(t("A pasta de destino mudou.","The export directory changed."));
            List<Path> moved=new ArrayList<>();
            try(Stream<Path> children=Files.list(stage)){
                for(Path child:(Iterable<Path>)children.filter(p->!p.getFileName().toString().equals(MANIFEST))::iterator){
                    checkCancelled();
                    Path entry=target.resolve(child.getFileName());
                    Files.move(child,entry);moved.add(entry);
                }
                // A non-atomic directory publish is complete only with this marker.
                checkCancelled();Files.move(stage.resolve(MANIFEST),target.resolve(MANIFEST));
            }catch(Exception failure){
                for(Path path:moved)try{removeStage(path);}catch(IOException cleanup){failure.addSuppressed(cleanup);}
                throw failure;
            }
        }finally{removeStage(stage);}
    }

    static void workbook(File destination,boolean replace,Work writer)throws Exception{
        Path target=destination.toPath().toAbsolutePath();
        Path staged=Files.createTempFile(target.getParent(),".spermtracej-",".xlsx");
        try{
            checkCancelled();writer.run(staged.toFile());verifyZip(staged,true);checkCancelled();
            if(!replace&&Files.exists(target,LinkOption.NOFOLLOW_LINKS))throw new FileAlreadyExistsException(target.toString());
            if(replace){
                // Do not fall back to replacement without an atomic guarantee.
                Files.move(staged,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }else{
                Files.move(staged,target);
            }
        }finally{Files.deleteIfExists(staged);}
    }

    private static boolean empty(Path directory)throws IOException{
        try(Stream<Path> files=Files.list(directory)){return !files.findAny().isPresent();}
    }

    private static String manifest(Path root,boolean verify)throws Exception{
        StringBuilder data=new StringBuilder();
        try(Stream<Path> tree=Files.walk(root)){
            for(Path file:(Iterable<Path>)tree.filter(Files::isRegularFile).sorted()::iterator){
                if(file.equals(root.resolve(MANIFEST)))continue;
                checkCancelled();
                String name=file.getFileName().toString();
                if(verify&&(name.endsWith(".zip")||name.endsWith(".xlsx")))verifyZip(file,name.endsWith(".xlsx"));
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                byte[] buffer=new byte[65536];int read;
                try(InputStream stream=Files.newInputStream(file)){
                    while((read=stream.read(buffer))!=-1)digest.update(buffer,0,read);
                }
                for(byte value:digest.digest())data.append(String.format(Locale.ROOT,"%02x",value&255));
                data.append("  ").append(root.relativize(file).toString().replace(File.separatorChar,'/')).append('\n');
            }
        }
        if(data.length()==0)throw new IOException(t("Exportação sem arquivos.","Export has no files."));
        return data.toString();
    }

    private static void verifyZip(Path file,boolean workbook)throws IOException{
        try(ZipFile zip=new ZipFile(file.toFile())){
            if(workbook&&(zip.getEntry("[Content_Types].xml")==null
                    ||zip.getEntry("xl/workbook.xml")==null||zip.getEntry("xl/worksheets/sheet1.xml")==null))
                throw new IOException(t("Planilha incompleta.","Incomplete workbook."));
            byte[] bytes=new byte[65536];
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                checkCancelled();
                ZipEntry entry=entries.nextElement();
                CRC32 crc=new CRC32();int n;
                try(InputStream input=zip.getInputStream(entry)){
                    while((n=input.read(bytes))!=-1)crc.update(bytes,0,n);
                }
                if(crc.getValue()!=entry.getCrc())throw new IOException("CRC mismatch: "+entry.getName());
            }
        }
    }

    private static void removeStage(Path root)throws IOException{
        if(!Files.exists(root,LinkOption.NOFOLLOW_LINKS))return;
        try(Stream<Path> tree=Files.walk(root)){
            for(Path file:(Iterable<Path>)tree.sorted(Comparator.reverseOrder())::iterator)Files.deleteIfExists(file);
        }
    }
}
