package spermtracej.v088test;

import ij.gui.Roi;
import java.util.*;

/** Cell-level, descriptive results. Original ROI and entry indices are retained. */
final class ReportStats {
    static final String METHOD="complete-case-z-euclidean-v1";
    static final class Cell {
        final ReportCollection.Photo photo;
        final int entry,id;
        final Roi roi;
        final double[] values;
        final String issue;
        Cell(ReportCollection.Photo p,int j,int id,Roi roi,double[] v){this(p,j,id,roi,v,null);}
        Cell(ReportCollection.Photo p,int j,int id,Roi roi,double[] v,String issue){
            this.photo=p;this.entry=j;this.id=id;this.roi=roi;this.values=v;this.issue=issue;
        }
        boolean complete(){
            if(roi==null)return false;
            for(double x:values)if(!valid(x))return false;
            return true;
        }
    }
    static boolean valid(double v){return Double.isFinite(v)&&v>0;}
    static double number(Properties props,String key){
        try{return Double.parseDouble(props.getProperty(key,"NaN"));}catch(NumberFormatException e){return Double.NaN;}
    }
    static double[] line(Properties props,String prefix){
        double[] v=new double[4];
        for(int i=0;i<4;i++){v[i]=number(props,prefix+i);if(!Double.isFinite(v[i]))throw new IllegalArgumentException("Invalid axis");}
        return v;
    }
    static boolean usable(Roi roi,Properties props,String prefix){
        return geometryIssue(roi,props,prefix)==null;
    }
    static String geometryIssue(Roi roi,Properties props,String prefix){
        return OutlineMeasurements.geometryIssue(roi,number(props,prefix+"width"),number(props,prefix+"height"));
    }
    static Cell measure(ReportCollection.Photo p,int entry,int id,Roi roi,String key){
        Properties props=p.source.original;
        String photoKey="job."+p.index+".";
        double[] axis=OutlineMeasurements.readGuide(props,key+"axis.",Boolean.parseBoolean(props.getProperty(key+"axis")));
        double[] width=OutlineMeasurements.readGuide(props,key+"width.",OutlineMeasurements.hasWidth(props,key));
        OutlineMeasurements m=OutlineMeasurements.resolve(roi,axis,width,number(props,photoKey+"width"),
                number(props,photoKey+"height"),p.scale);
        return new Cell(p,entry,id,roi,m.values,m.issue());
    }
    static final class Summary {
        int n,uncalibrated,invalid;
        double mean,m2,min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        void add(double x){
            n++;double delta=x-mean;mean+=delta/n;m2+=delta*(x-mean);
            min=Math.min(min,x);max=Math.max(max,x);
        }
        double sd(){return n>1?Math.sqrt(Math.max(0,m2)/(n-1)):Double.NaN;}
    }
    static Summary[] summaries(){return new Summary[]{new Summary(),new Summary(),new Summary(),new Summary()};}
    static class Group {
        final Summary[] stats=summaries();
        final List<Cell> candidates=new ArrayList<>();
        final Map<List<String>,Summary[]> ejaculates=new LinkedHashMap<>();
        final Set<String> animals=new HashSet<>();
        Cell representative;
        double distance;
        int images,cells;
        void add(ReportCollection.Photo p){
            images++;
            for(int j:p.accepted.keySet())if(!p.excluded.contains(j)){
                cells++;Cell c=p.measured.get(j);
                String animal=p.value(1),ej=p.value(6);
                if(!animal.isEmpty())animals.add(animal);
                Summary[] sub=ej.isEmpty()?null:ejaculates.computeIfAbsent(sample(p),k->summaries());
                for(int i=0;i<4;i++){
                    double v=c==null?Double.NaN:c.values[i];
                    if(!valid(p.scale))stats[i].uncalibrated++;
                    else if(!valid(v))stats[i].invalid++;
                    else{stats[i].add(v);if(sub!=null)sub[i].add(v);}
                }
                if(c!=null&&c.complete())candidates.add(c);
            }
        }
        void select(){
            Summary[] center=summaries();
            for(Cell c:candidates)for(int i=0;i<4;i++)center[i].add(c.values[i]);
            double best=Double.POSITIVE_INFINITY;
            for(Cell c:candidates){
                double sum=0;
                for(int i=0;i<4;i++){double s=center[i].sd();if(s>0){double z=(c.values[i]-center[i].mean)/s;sum+=z*z;}}
                if(sum<best || (sum==best && earlier(c,representative))){best=sum;representative=c;}
            }
            distance=Math.sqrt(best);
        }
    }
    static List<String> sample(ReportCollection.Photo p){
        String animal=p.value(1);
        return Arrays.asList(animal,AnalysisPlan.dateKey(p),p.value(6),animal.isEmpty()?p.source.fingerprint:"");
    }
    static boolean earlier(Cell a,Cell b){
        if(b==null)return true;
        int f=a.photo.source.fingerprint.compareTo(b.photo.source.fingerprint);
        if(f!=0)return f<0;
        if(a.photo.index!=b.photo.index)return a.photo.index<b.photo.index;
        if(a.id!=b.id)return a.id<b.id;
        return a.entry<b.entry;
    }
    final Map<List<String>,Group> groups;
    int images,cells,uncalibrated,duplicates,duplicateIds;
    final int[] missing=new int[10];
    ReportStats(Comparator<List<String>> order){groups=new TreeMap<>(order);}
    ReportStats(ReportCollection data){
        groups=new TreeMap<>(data.groupOrder());
        Set<String> seen=new HashSet<>();
        for(ReportCollection.Photo p:data.photos()){
            if(!seen.add(p.key))duplicates++;
            duplicateIds+=p.accepted.size()-new HashSet<Integer>(p.accepted.values()).size();
            if(!p.eligible())continue;
            images++;cells+=p.cells();if(!valid(p.scale))uncalibrated++;
            for(int i=0;i<missing.length;i++)if(p.value(i).isEmpty()&&!(i==3&&p.baselineShared()))missing[i]++;
            List<String> group=Arrays.asList(p.value(data.row),data.column<0?"":p.value(data.column));
            groups.computeIfAbsent(group,k->new Group()).add(p);
        }
        for(Group g:groups.values())g.select();
    }
}
