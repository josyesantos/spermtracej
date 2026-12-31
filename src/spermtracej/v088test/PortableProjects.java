package spermtracej.v088test;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.swing.filechooser.FileFilter;

/** Project selectors and read-only identity lookup in a user-selected directory. */
final class PortableProjects {
    static boolean named(String name){
        String lower=name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".morfproj")||lower.endsWith(".morfproj.zip");
    }
    static final FileFilter FILTER=new FileFilter(){
        public boolean accept(File file){return file.isDirectory()||named(file.getName());}
        public String getDescription(){return "*.morfproj, *.morfproj.zip";}
    };
    static String t(String pt,String en){return UiText.english?en:pt;}
    static void checkRoot(ZipFile zip)throws IOException{
        if(zip.getEntry("project.properties")!=null)return;
        Enumeration<? extends ZipEntry> entries=zip.entries();
        while(entries.hasMoreElements()){
            ZipEntry e=entries.nextElement();
            if(!e.isDirectory()&&named(e.getName()))throw new IOException(t(
                "Este ZIP contém um projeto interno. Extraia o arquivo de projeto para uma pasta e selecione-o.",
                "This ZIP contains a nested project. Extract the project file to a folder and select it."));
        }
        throw new IOException(t("Arquivo incompatível: falta project.properties na raiz.","Unsupported file: project.properties is missing from the archive root."));
    }
    static String signature(File file)throws Exception{
        ProjetoSapajus.validateArchive(file);
        try(ZipFile z=new ZipFile(file)){
            checkRoot(z);
            Properties p=ProjetoSapajus.readProperties(z);
            checkManifest(p);
            return ReportCollection.digest(z);
        }
    }
    static void checkManifest(Properties p)throws IOException{
        ProjetoSapajus.checkStructure(p);
        if(Boolean.parseBoolean(p.getProperty("stateOnly")))
            throw new IOException(t("Formato ou versão incompatível com um projeto completo.","Unsupported full project format or version."));
    }
    static Map<String,List<File>> index(File directory)throws IOException{
        File[] files=directory.listFiles(f->f.isFile()&&named(f.getName()));
        if(files==null)throw new IOException(t("Não foi possível ler a pasta.","Cannot read the directory."));
        Arrays.sort(files);Map<String,List<File>> result=new HashMap<>();
        for(File f:files){
            String id;
            try{id=signature(f);}catch(IOException|IllegalArgumentException ex){continue;}
            catch(Exception ex){throw new IOException(ex);}
            result.computeIfAbsent(id,k->new ArrayList<>()).add(f);
        }
        return result;
    }
}
