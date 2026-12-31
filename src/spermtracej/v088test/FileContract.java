package spermtracej.v088test;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import java.util.Properties;
import java.util.regex.Pattern;

import static spermtracej.v088test.PortableProjects.t;

/** Shared structural contract; the commercial release does not determine readability. */
final class FileContract {
    private static final String VERSION="stj.structure";
    private static final String WRITER="stj.writer";
    private static final String REQUIRED="stj.requires";
    private static final String EXTENSION="extension.";

    static void stamp(Properties p){
        p.setProperty(VERSION,"1");
        p.setProperty(WRITER,SpermPanel.RELEASE);
    }

    static boolean legacy(Properties p){return !p.containsKey(VERSION);}

    static void requireSupported(Properties p,String label)throws IOException{
        if(!"1".equals(p.getProperty(VERSION,"1"))||!p.getProperty(REQUIRED,"").trim().isEmpty())
            throw incompatible(label);
    }

    static void requireKnown(Properties p,Pattern known,String label)throws IOException{
        requireSupported(p,label);
        for(String k:p.stringPropertyNames())
            if(!VERSION.equals(k)&&!WRITER.equals(k)&&!REQUIRED.equals(k)&&!k.startsWith(EXTENSION)
                &&!known.matcher(k).matches())throw incompatible(label+" ("+k+")");
    }

    static Properties extensions(Properties p){
        Properties copy=new Properties();
        for(String key:p.stringPropertyNames())if(key.startsWith(EXTENSION))copy.setProperty(key,p.getProperty(key));
        return copy;
    }

    static void preserveDestination(Properties previous,Properties next,String label)throws IOException{
        for(String key:extensions(previous).stringPropertyNames())
            if(!previous.getProperty(key).equals(next.getProperty(key)))throw incompatible(label+" ("+key+")");
    }

    static void checkWriteInterrupted()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException(t(
            "Gravação interrompida. O arquivo original foi preservado.",
            "Write interrupted. The original file was preserved."));
    }

    /** Keep every pre-existing backup; a collision only changes the new copy's name. */
    static Path copyBackup(Path source,Path preferred)throws IOException{
        checkWriteInterrupted();
        if(Files.notExists(preferred,LinkOption.NOFOLLOW_LINKS)){
            try{return Files.copy(source,preferred);}
            catch(FileAlreadyExistsException collision){/* Another copy won the preferred name. */}
        }
        String name=preferred.getFileName().toString();
        int suffix=name.lastIndexOf('.');
        if(suffix<0)suffix=name.length();
        Path alternate=preferred.resolveSibling(name.substring(0,suffix)+"."+UUID.randomUUID()+name.substring(suffix));
        return Files.copy(source,alternate);
    }

    static void backupLegacy(java.nio.file.Path original,byte[] bytes)throws IOException{
        java.nio.file.Path backup=java.nio.file.Files.createTempFile(original.getParent(),original.getFileName()+".pre-c13-",".bak");
        boolean verified=false;
        try(java.io.FileOutputStream file=new java.io.FileOutputStream(backup.toFile())){
            file.write(bytes);file.getFD().sync();
            verified=java.util.Arrays.equals(bytes,java.nio.file.Files.readAllBytes(backup));
            if(!verified)throw new IOException(t("A cópia de segurança não conferiu.","Backup verification failed."));
        }finally{if(!verified)java.nio.file.Files.deleteIfExists(backup);}
    }

    static IOException incompatible(String label){
        return new IOException(t("Estrutura incompatível ou não reconhecida. Arquivo preservado: ",
            "Unsupported or unrecognized file structure. File preserved: ")+label);
    }

    static IOException migrateCopy(String label){
        return new IOException(t("Use Salvar como e escolha um arquivo novo para atualizar o formato. O original foi preservado: ",
            "Use Save as and choose a new file to upgrade the format. The original was preserved: ")+label);
    }
}
