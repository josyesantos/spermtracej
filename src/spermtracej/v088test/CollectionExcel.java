package spermtracej.v088test;

import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Exports indexed results from the collection snapshot without opening images. */
final class CollectionExcel {
    final boolean en;
    CollectionExcel(boolean english){en=english;}
    String t(String pt,String english){return en?english:pt;}
    Object date(String value){
        for(DateTimeFormatter format:Arrays.asList(DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT))){
            try{return LocalDate.parse(value,format);}catch(DateTimeParseException ignored){}
        }
        return value;
    }
    int[] write(File target,String collection,ReportCollection data,boolean cells,boolean stats,boolean meta)throws Exception{
        return write(target,collection,data,cells,stats,meta,null,null);
    }
    int[] write(File target,String collection,ReportCollection data,boolean cells,boolean stats,boolean meta,AnalysisPlan plan,ReportStats generated)throws Exception{
        List<String> names=new ArrayList<>();List<List<Object[]>> sheets=new ArrayList<>();
        List<Object[]> records=new ArrayList<>(),summary=new ArrayList<>(),sources=new ArrayList<>();
        if(cells){names.add(t("Medidas consolidadas","Consolidated measurements"));sheets.add(records);}
        if(stats){names.add(t("Estatísticas descritivas","Descriptive statistics"));sheets.add(summary);}
        if(meta){names.add(t("Projetos e metadados","Projects and metadata"));sheets.add(sources);}
        if(names.isEmpty())throw new IllegalArgumentException(t("Selecione uma tabela.","Select a table."));
        records.add(new Object[]{t("Projeto","Project"),t("Arquivo do projeto","Project file"),t("Diretório original","Original directory"),t("Imagem","Image"),t("Índice da imagem (base 0)","Image index (zero based)"),t("ID da célula","Cell ID"),t("Índice da entrada (base 0)","Entry index (zero based)"),
            t("Espécie","Species"),t("Coloração","Stain"),"Animal",t("Grupo","Group"),t("Tratamento","Treatment"),t("Classificação experimental","Experimental classification"),t("Origem da classificação","Classification source"),t("Fase","Stage"),t("Ejaculado","Ejaculate"),t("Data da coleta","Collection date"),t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)","µm/px",t("Origem da calibração","Calibration source"),t("Estado da medição","Measurement status"),t("Origem das medidas","Measurement source"),t("Perfil","Profile"),t("Morfotipo","Morphotype"),t("Caminho relativo","Relative path"),t("Caminho original","Original path"),t("Método do contorno","Outline method"),t("Confirmação individual (µm/px)","Individual confirmation (µm/px)"),t("Escala do lote gravada (µm/px)","Recorded batch scale (µm/px)"),t("Largura do pixel gravada","Recorded pixel width"),t("Altura do pixel gravada","Recorded pixel height"),t("Unidade gravada","Recorded unit"),t("Origem da fase","Stage source"),t("Origem do tratamento","Treatment source"),t("Fase da proposta","Proposal stage")});
        sources.add(new Object[]{t("Coleção","Collection"),t("Versão","Version"),t("Data de exportação","Export date"),t("Arquivo do projeto","Project file"),t("Imagens incluídas","Included images"),t("Imagens fora do conjunto","Images outside selection"),t("Células incluídas","Included cells"),t("Imagens basais compartilhadas","Shared baseline images"),t("Células basais compartilhadas","Shared baseline cells"),t("Aceitas fora do conjunto","Accepted cells outside selection"),t("Sem escala válida","No valid scale"),t("Escalas conflitantes","Conflicting scales"),t("Sem tratamento","Missing treatment"),t("Sem fase","Missing stage"),t("Sem animal","Missing animal"),t("Sem ejaculado","Missing ejaculate"),t("Critério","Inclusion criterion")});
        int images=0,count=0,pending=0;
        for(ReportCollection.Source s:data.sources){
            try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(s.file)){
                if(!s.fingerprint.equals(ReportCollection.digest(zip)))throw new IOException(t("Origem modificada: ","Source changed: ")+s.file);
            }
            int n=0,eligible=0,total=0,missing=0,conflicts=0,basalImages=0,basalCells=0;int[] absent=new int[10];
            for(ReportCollection.Photo p:s.photos){
                total+=p.accepted.size();if(!p.eligible()||(plan!=null&&!plan.selection.containsKey(p)))continue;n++;
                if(p.baselineShared()){basalImages++;basalCells+=p.cells();}
                if(!Double.isFinite(p.scale))missing++;if(p.origin==ReportCalibration.CONFLICT)conflicts++;
                for(int i=0;i<10;i++)if(p.value(i).isEmpty()&&!(i==3&&p.baselineShared()))absent[i]++;
                for(int key:p.accepted.keySet())if(!p.excluded.contains(key)){
                    eligible++;ReportStats.Cell c=p.measured.get(key);if(c==null||!c.complete())pending++;
                    if(!cells)continue;
                    double[] v=c==null?new double[]{Double.NaN,Double.NaN,Double.NaN,Double.NaN}:c.values;
                    String status=c==null||!c.complete()?t("Aceita · conferir","Accepted · review"):t("Aceita","Accepted");
                    String prefix="job."+p.index+".";
                    records.add(new Object[]{s.toString(),s.file.toString(),p.directory,p.name,Integer.toString(p.index),s.original.getProperty("job."+p.index+".entry."+key+".id",p.accepted.get(key).toString()),Integer.toString(key),p.value(0),CatalogLabels.display(7,p.value(7),en),p.value(1),p.value(2),p.value(3),p.baselineShared()?t("Basal compartilhada · pré-tratamentos","Shared baseline · pre-treatment"):"",p.baselineOrigin(),p.value(4),p.value(6),date(p.value(5)),positive(v[0]),positive(v[1]),positive(v[2]),positive(v[3]),p.scale,p.calibration==null?p.origin.label(en):p.calibration.sourceLabel(en),status,c==null?null:t("ROI e eixos do projeto","Project ROI and axes"),p.value(8),CatalogLabels.display(9,p.value(9),en),p.relativePath(),p.path,s.original.getProperty("job."+p.index+".entry."+key+".method",""),ReportStats.number(s.original,prefix+"confirmed"),ReportStats.number(s.original,"shared"),ReportStats.number(s.original,prefix+"pixelWidth"),ReportStats.number(s.original,prefix+"pixelHeight"),s.original.getProperty(prefix+"unit","" ),p.origin(4),p.origin(3),p.proposalPhase(key)});
                }
            }
            images+=n;count+=eligible;
            sources.add(new Object[]{collection,SpermPanel.RELEASE,LocalDate.now(),s.file.toString(),n,s.photos.size()-n,eligible,basalImages,basalCells,total-eligible,missing,conflicts,absent[3],absent[4],absent[1],absent[6],t("Imagem incluída e célula aceita e incluída","Included image and accepted included cell")});
        }
        if(plan!=null){
            String[] labels=en?new String[]{"Species","Animal","Group","Treatment","Stage","Collection date","Ejaculate","Stain","Profile","Morphotype"}:new String[]{"Espécie","Animal","Grupo","Tratamento","Fase","Coleta","Ejaculado","Coloração","Perfil","Morfotipo"};
            List<Object[]> config=new ArrayList<>();names.add(t("Análise","Analysis"));sheets.add(config);
            config.add(new Object[]{t("Item","Item"),t("Campo","Field"),t("Valor ou motivo","Value or reason"),t("Arquivo do projeto","Project file"),t("Índice da imagem (base 0)","Image index (zero based)"),t("Índice da entrada (base 0)","Entry index (zero based)"),t("ID da célula","Cell ID"),t("Quantidade","Count")});
            configRow(config,t("Configuração","Settings"),t("Unidade descritiva","Descriptive unit"),AnalysisPlan.unitName(plan.config.unit),null,null,null,null);
            configRow(config,t("Configuração","Settings"),t("Agregação","Aggregation"),AnalysisPlan.method(plan.config.unit),null,null,null,null);
            List<String> factors=new ArrayList<>();for(int i:plan.config.factors)factors.add(labels[i]);
            configRow(config,t("Configuração","Settings"),t("Agrupar por","Group by"),factors.isEmpty()?t("Nenhum","None"):String.join(" × ",factors),null,null,null,null);
            if(plan.config.filters.isEmpty())configRow(config,t("Filtro","Filter"),"",t("Todos os incluídos","All included"),null,null,null,null);
            for(Map.Entry<Integer,Set<String>> filter:plan.config.filters.entrySet())
                for(String value:filter.getValue())configRow(config,t("Filtro","Filter"),labels[filter.getKey()],AnalysisPlan.label(filter.getKey(),value),null,null,null,null);
            for(Map.Entry<ReportCollection.Photo,Set<String>> baseline:plan.baselineTreatments.entrySet()){
                String matches=baseline.getValue().isEmpty()?t("Sem vínculo de amostra identificado","No matching sample identified"):String.join(", ",baseline.getValue());
                configRow(config,t("Referência basal","Baseline reference"),t("Tratamentos da mesma amostra","Treatments from the same sample"),matches,baseline.getKey(),null,null,null);
            }
            for(AnalysisPlan.Issue issue:plan.issues)configRow(config,t("Aviso","Warning"),"",issue.detail,issue.photo,issue.entry,issue.entry==null?null:issue.photo.accepted.get(issue.entry),null);
            for(ReportCollection.Source src:data.sources)for(ReportCollection.Photo photo:src.photos){
                if(!plan.selection.containsKey(photo)){
                    String reason=photo.eligible()?t("Filtro analítico","Analysis filter"):t("Exclusão da coleção","Collection exclusion");
                    configRow(config,t("Imagem fora do conjunto","Image outside selection"),"",reason,photo,null,null,photo.accepted.size());
                }else for(int j:photo.excluded)configRow(config,t("Célula fora do conjunto","Cell outside selection"),"",t("Exclusão individual","Individual exclusion"),photo,j,photo.accepted.get(j),1);
            }
            if(stats){
                List<Object> header=new ArrayList<Object>(factors);
                Collections.addAll(header,t("Parâmetro","Parameter"),"n",t("Média","Mean"),t("DP","SD"),t("Mínimo","Minimum"),t("Máximo","Maximum"),t("Imagens","Images"),t("Células","Cells"),t("Unidades","Units"),t("Unidade descritiva","Descriptive unit"));summary.add(header.toArray());
                String[] params={t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};
                for(Map.Entry<List<String>,ReportStats.Group> e:generated.groups.entrySet())for(int i=0;i<4;i++){
                    List<Object> row=new ArrayList<>();
                    for(int j=0;j<e.getKey().size();j++)row.add(AnalysisPlan.label(plan.config.factors.get(j),e.getKey().get(j)));
                    ReportStats.Summary m=e.getValue().stats[i];AnalysisPlan.Count n=plan.groups.get(e.getKey());
                    Collections.addAll(row,params[i],m.n,m.n>0?m.mean:null,m.n>1?m.sd():null,m.n>0?m.min:null,m.n>0?m.max:null,n.images,n.cells,n.units(plan.config.unit),AnalysisPlan.unitName(plan.config.unit));summary.add(row.toArray());
                }
            }
        }else if(stats){
            String[] fields=en?new String[]{"Species","Animal","Group","Treatment","Stage","Date","Ejaculate","Stain","Profile","Morphotype"}:new String[]{"Espécie","Animal","Grupo","Tratamento","Fase","Data","Ejaculado","Coloração","Perfil","Morfotipo"};
            summary.add(new Object[]{fields[data.row],data.column<0?t("Sem coluna","No column"):fields[data.column],t("Parâmetro","Parameter"),"n",t("Média","Mean"),t("DP","SD"),t("Mínimo","Minimum"),t("Máximo","Maximum"),t("Células","Cells"),t("Imagens","Images"),t("Animais","Animals"),t("Ejaculados","Ejaculates"),t("Sem escala","Uncalibrated"),t("Inválidas","Invalid")});
            String[] params={t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)"};
            for(Map.Entry<List<String>,ReportStats.Group> e:new ReportStats(data).groups.entrySet())for(int i=0;i<4;i++){
                ReportStats.Group g=e.getValue();ReportStats.Summary m=g.stats[i];
                summary.add(new Object[]{CatalogLabels.display(data.row,e.getKey().get(0),en),CatalogLabels.display(data.column,e.getKey().get(1),en),params[i],m.n,m.n==0?null:m.mean,m.sd(),m.min,m.max,g.cells,g.images,g.animals.size(),g.ejaculates.size(),m.uncalibrated,m.invalid});
            }
        }
        if(plan!=null&&stats){
            List<Object[]> reps=new ArrayList<>();names.add(t("Representativas","Representative cells"));sheets.add(reps);
            reps.add(new Object[]{t("Grupo analítico","Analysis group"),t("Arquivo do projeto","Project file"),t("Pasta","Directory"),t("Imagem","Image"),t("Índice da imagem (base 0)","Image index (zero based)"),t("ID da célula","Cell ID"),t("Índice da entrada (base 0)","Entry index (zero based)"),t("Área","Area")+" (µm²)",t("Perímetro","Perimeter")+" (µm)",t("Comprimento","Length")+" (µm)",t("Largura","Width")+" (µm)","µm/px",t("Origem da calibração","Calibration source"),t("Critério","Criterion"),t("Distância z","z-distance"),t("Candidatas","Candidates")});
            for(Map.Entry<List<String>,ReportStats.Group> entry:generated.groups.entrySet()){
                String group=AnalysisPlan.groupName(plan.config.factors,entry.getKey());ReportStats.Group g=entry.getValue();ReportStats.Cell c=g.representative;
                if(c==null){reps.add(new Object[]{group,null,null,null,null,null,null,null,null,null,null,null,null,ReportStats.METHOD,null,0});continue;}
                ReportCollection.Photo p=c.photo;reps.add(new Object[]{group,p.source.file.toString(),p.directory,p.name,p.index,c.id,c.entry,c.values[0],c.values[1],c.values[2],c.values[3],p.scale,p.calibration==null?p.origin.label(en):p.calibration.sourceLabel(en),ReportStats.METHOD,g.distance,g.candidates.size()});
            }
            if(images!=generated.images||count!=generated.cells)throw new IOException(t("Contagens diferentes do relatório. Gere novamente.","Counts differ from report. Generate again."));
        }
        ExportTransaction.workbook(target,target.exists(),
                staged->ExcelLote.write(staged,names.toArray(new String[0]),sheets));
        return new int[]{plan==null?data.sources.size():plan.projects.size(),images,count,pending};
    }
    void configRow(List<Object[]> rows,String item,String field,String value,ReportCollection.Photo p,Integer entry,Integer id,Integer count){
        rows.add(new Object[]{item,field,value,p==null?null:p.source.file.toString(),p==null?null:p.index,entry,id,count});
    }
    Object positive(double v){return ReportStats.valid(v)?v:null;}
    void dialog(ReportsWindow w){
        if(w.analysis.published!=null&&w.analysis.published.confirmedPairs>0){
            String warning=w.analysis.published.confirmedPairs+t(" par(es) de fotografias com pixels idênticos. As mensurações incluídas serão exportadas. Deseja continuar?"," pair(s) of photos with identical pixels. Included measurements will be exported. Continue?");
            if(JOptionPane.showConfirmDialog(w.root,warning,t("Revisar fotografias","Review photos"),JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)!=JOptionPane.YES_OPTION)return;
        }
        String name=w.collectionFile==null?"":w.collectionFile.getName().replaceFirst("(?i)\\.morfcol$","");
        JFileChooser choose=new JFileChooser();choose.setFileFilter(new FileNameExtensionFilter("Excel","xlsx"));choose.setSelectedFile(new File(t("medidas_colecao","collection_measurements")+(name.isEmpty()?"":"_"+name)+".xlsx"));
        if(choose.showSaveDialog(w.root)!=0)return;
        File f=choose.getSelectedFile();if(!f.getName().toLowerCase(Locale.ROOT).endsWith(".xlsx"))f=new File(f+".xlsx");
        if(f.exists()&&JOptionPane.showConfirmDialog(w.root,t("Substituir arquivo?","Replace file?"),f.getName(),JOptionPane.YES_NO_OPTION)!=0)return;
        final AnalysisPlan plan=w.analysis.published;final ReportStats generated=w.analysis.result;
        if(plan==null||generated==null)return;
        final File dest=f;
        JDialog wait=new JDialog(w.frame,t("Exportando","Exporting"),true);PluginWindowIcon.apply(wait);wait.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);JProgressBar progress=new JProgressBar();progress.setIndeterminate(true);wait.add(progress);wait.pack();wait.setLocationRelativeTo(w.frame);
        new SwingWorker<int[],Void>(){
            protected int[] doInBackground()throws Exception{return write(dest,name,plan.data,true,true,true,plan,generated);}
            protected void done(){wait.dispose();try{int[] n=get();JOptionPane.showMessageDialog(w.root,ReportAppearance.count(n[0],"projeto","projetos","project","projects")+" · "+ReportAppearance.units(AnalysisPlan.Unit.IMAGE,n[1],UiText.english)+" · "+ReportAppearance.count(n[2],"célula incluída","células incluídas","included cell","included cells")+" · "+n[3]+t(" com medidas pendentes"," with incomplete measurements"));}
                catch(Exception e){JOptionPane.showMessageDialog(w.root,String.valueOf(e.getCause()));}}
        }.execute();wait.setVisible(true);
    }
}
