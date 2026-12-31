package spermtracej.v088test;

import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.FutureTask;
import javax.swing.*;
import static spermtracej.v088test.PortableProjects.t;

/** Work on recorded links separately from a scientifically usable collection. */
final class CollectionRecovery {
    static final class Link {
        final String key,original,id,name;
        final Set<File> choices=new LinkedHashSet<>();
        File selected;
        String issue="";
        Link(int index,Properties state)throws IOException{
            key=index+".file";original=state.getProperty(key);id=state.getProperty(index+".signature");
            if(original==null||id==null||id.isEmpty())throw new IOException(t("Vínculo incompleto na coleção.","Incomplete collection link."));
            name=new File(original.replace('\\','/')).getName();
        }
        String status(){
            if(selected!=null)return t("Compatível","Compatible");
            if(choices.size()>1)return t("Confirmar cópia","Choose copy");
            return issue.isEmpty()?t("Ausente","Missing"):issue;
        }
    }
    final File source;
    final Properties saved;
    final List<Link> links=new ArrayList<>();
    private final Map<Integer,List<String>> indexedPhotos;
    CollectionRecovery(File src)throws Exception{
        source=src;saved=ReportCollection.readCollection(src);
        indexedPhotos=ReportCollection.indexedPhotos(saved);
        int count=Integer.parseInt(saved.getProperty("count"));
        for(int i=0;i<count;i++){
            Link link=new Link(i,saved);links.add(link);File old=new File(link.original);
            if(old.isFile())try{select(link,old);}catch(Exception ex){link.issue=ex.getMessage();}
        }
    }
    void select(Link link,File f)throws Exception{
        if(!PortableProjects.named(f.getName()))throw new IOException(t("Identidade não confirmada. Selecione um arquivo de projeto.","Unconfirmed identity. Select a project file."));
        String signature;
        try{signature=PortableProjects.signature(f);}catch(IOException|IllegalArgumentException ex){
            throw new IOException(t("Arquivo ilegível ou estrutura inválida: ","Unreadable file or invalid structure: ")+f.getName(),ex);
        }
        if(!link.id.equals(signature))throw new IOException(mismatch());
        link.selected=f.getCanonicalFile();link.choices.add(link.selected);link.issue="";
    }
    static String mismatch(){
        return t("Projeto válido, mas com assinatura diferente da versão registrada. Ele pode ter sido salvo novamente. A associação automática foi bloqueada.",
                 "Valid project with a signature different from the recorded version. It may have been saved again. Automatic linking was blocked.");
    }
    static String normalized(String n){return n.toLowerCase(Locale.ROOT).replaceFirst("[.]morfproj(?:[.]zip)?$","");}
    void scan(File folder)throws Exception{
        File[] files=folder.listFiles(f->f.isFile()&&PortableProjects.named(f.getName()));
        if(files==null)throw new IOException(t("Não foi possível ler a pasta.","Cannot read folder."));
        Arrays.sort(files);
        Set<Link> pending=new HashSet<>();for(Link l:links)if(l.selected==null)pending.add(l);
        for(File f:files){
            String id=null;
            try{id=PortableProjects.signature(f);}catch(IOException|IllegalArgumentException invalid){/* report matching names below */}
            for(Link l:pending){
                if(l.id.equals(id))l.choices.add(f.getCanonicalFile());
                else if(normalized(l.name).equals(normalized(f.getName())))
                    l.issue=id==null?t("Ilegível ou inválido","Unreadable or invalid"):mismatch();
            }
        }
        for(Link l:pending)if(l.choices.size()==1)l.selected=l.choices.iterator().next();
    }
    int found(){int n=0;for(Link l:links)if(l.selected!=null)n++;return n;}
    void saveCopy(File target)throws Exception{
        if(!target.getName().toLowerCase(Locale.ROOT).endsWith(".morfcol")||
            Files.exists(target.toPath(),LinkOption.NOFOLLOW_LINKS))
            throw new IOException(t("Escolha um novo nome .morfcol.","Choose a new .morfcol filename."));
        checkSourceUnchanged();
        Properties copy=new Properties();copy.putAll(saved);
        for(int i=0;i<links.size();i++){
            Link link=links.get(i);
            if(link.selected==null)continue;
            if(!link.id.equals(PortableProjects.signature(link.selected)))
                throw new IOException(t("Origem alterada: ","Changed source: ")+link.name);
            ReportCollection.validatePhotoLinks(indexedPhotos.get(i),link.selected,link.id);
            copy.setProperty(link.key,link.selected.toString());
        }
        FileContract.checkWriteInterrupted();
        copy.setProperty("integrity.sha256",ReportCollection.checksum(copy));
        Path dest=target.toPath().toAbsolutePath(),tmp=Files.createTempFile(dest.getParent(),"stj-recovery-",".tmp");
        try{
            try(FileOutputStream out=new FileOutputStream(tmp.toFile())){copy.store(out,"SpermTraceJ");out.getFD().sync();}
            if(!copy.equals(ReportCollection.readCollection(tmp.toFile())))throw new IOException("Collection verification failed");
            checkSourceUnchanged();
            FileContract.checkWriteInterrupted();
            Files.move(tmp,dest);
        }finally{Files.deleteIfExists(tmp);}
    }
    private void checkSourceUnchanged()throws Exception{
        if(!saved.equals(ReportCollection.readCollection(source)))
            throw new IOException(t("A coleção mudou em disco. Abra-a novamente.","Collection changed on disk. Reopen it."));
    }
    ReportCollection open()throws Exception{
        if(found()!=links.size())throw new IOException(t("Coleção incompleta.","Incomplete collection."));
        checkSourceUnchanged();
        List<File> resolved=new ArrayList<>();for(Link l:links)resolved.add(l.selected);
        return ReportCollection.restore(source,saved,null,resolved);
    }
    static <T>T dialog(java.util.concurrent.Callable<T> action)throws Exception{
        FutureTask<T> task=new FutureTask<>(action);SwingUtilities.invokeAndWait(task);return task.get();
    }
    ReportCollection recover(ReportsWindow w,JDialog owner)throws Exception{
        File directory=source.getAbsoluteFile().getParentFile();
        while(true){
            final File start=directory;
            int[] decision=dialog(()->{
                String[][] rows=new String[links.size()][3];int first=0;
                for(int i=links.size()-1;i>=0;i--){
                    Link l=links.get(i);if(l.selected==null)first=i;
                    rows[i]=new String[]{l.name,l.status(),l.selected==null?l.original:l.selected.toString()};
                }
                JTable table=new JTable(rows,new String[]{t("Projeto","Project"),t("Situação","Status"),t("Caminho","Path")}){
                    public boolean isCellEditable(int r,int c){return false;}
                    public String getToolTipText(java.awt.event.MouseEvent e){int r=rowAtPoint(e.getPoint());return r<0?null:rows[r][columnAtPoint(e.getPoint())==1?1:2];}
                };
                table.setRowSelectionInterval(first,first);table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
                JPanel p=new JPanel(new BorderLayout(0,6));
                p.add(new JLabel(found()+" / "+links.size()+t(" projetos localizados. Selecione uma linha para localizar um arquivo."," projects found. Select a row to locate a file.")),BorderLayout.NORTH);
                JScrollPane scroll=new JScrollPane(table);scroll.setPreferredSize(new Dimension(610,200));p.add(scroll);
                if(found()<links.size())p.add(new JLabel(t("Coleção incompleta. Salve uma cópia ou localize os demais antes da análise.","Incomplete collection. Save a copy or locate the remaining projects before analysis.")),BorderLayout.SOUTH);
                String[] opts={t("Buscar na pasta","Search folder"),t("Selecionar arquivo","Select file"),t("Salvar cópia","Save copy"),t("Confirmar e abrir","Confirm and open"),t("Fechar","Close")};
                return new int[]{JOptionPane.showOptionDialog(owner,p,t("Recuperar vínculos da coleção","Recover collection links"),JOptionPane.DEFAULT_OPTION,JOptionPane.PLAIN_MESSAGE,null,opts,opts[0]),table.getSelectedRow()};
            });
            int op=decision[0];if(op<0||op==4)return null;
            try{
                if(op==3)return open();
                if(op==2){
                    File out=dialog(()->{JFileChooser f=w.chooser("morfcol");f.setCurrentDirectory(start);f.setSelectedFile(new File(start,"recovered-"+source.getName()));return f.showSaveDialog(owner)==0?f.getSelectedFile():null;});
                    if(out!=null){if(!out.getName().toLowerCase(Locale.ROOT).endsWith(".morfcol"))out=new File(out+".morfcol");
                        saveCopy(out);message(owner,t("Cópia salva com todos os vínculos. Reabra-a para continuar depois.","Copy saved with all links. Reopen it to continue later."));}
                }else if(op==0){
                    File dir=dialog(()->{JFileChooser f=new JFileChooser(start);f.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);f.setFileFilter(PortableProjects.FILTER);
                        f.setDialogTitle(t("Escolha a pasta ou um projeto dentro dela para pesquisar todos","Choose the folder or a project inside it to search all"));
                        if(f.showOpenDialog(owner)!=0)return null;File v=f.getSelectedFile();return v.isDirectory()?v:v.getParentFile();});
                    if(dir!=null){directory=dir;scan(dir);}
                }else{
                    Link l=links.get(decision[1]);
                    File f=dialog(()->{
                        if(l.choices.size()>1){
                            List<Object> options=new ArrayList<Object>(l.choices);
                            options.add(t("Procurar outro arquivo…","Browse for another file…"));
                            Object choice=JOptionPane.showInputDialog(owner,l.name,t("Confirmar uma das cópias","Confirm one of the copies"),JOptionPane.QUESTION_MESSAGE,null,options.toArray(),options.get(0));
                            if(choice==null || choice instanceof File)return (File)choice;
                        }
                        JFileChooser choose=w.chooser("morfproj");choose.setCurrentDirectory(start);choose.setDialogTitle(t("Escolha o arquivo de ","Choose the project file for ")+l.name);
                        if(l.choices.size()>1)choose.setCurrentDirectory(l.choices.iterator().next().getParentFile());
                        return choose.showOpenDialog(owner)==0?choose.getSelectedFile():null;});
                    if(f!=null){select(l,f);directory=f.getParentFile();}
                }
            }catch(Exception ex){message(owner,ex.getMessage());}
        }
    }
    static void message(Component parent,String text)throws Exception{dialog(()->{JOptionPane.showMessageDialog(parent,text);return null;});}
}
