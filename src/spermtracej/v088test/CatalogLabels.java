package spermtracej.v088test;

import java.util.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicComboBoxEditor;
import java.awt.Component;

/** Only presentation strings cross this boundary; profile and grouping keys stay raw. */
final class CatalogLabels {
    private static final Map<String,String> shapes=new HashMap<>();
    static{
        String[][] terms={{"Arredondada","Round"},{"Ovalada","Oval"},{"Alongada","Elongated"},{"Falciforme","Falciform"},
            {"Complexa","Complex"},{"Indeterminada","Undetermined"},{"Não determinada","Undetermined"},
            {"Oval ou elíptica","Oval or elliptical"},{"Ovalada / elíptica","Oval / elliptical"},
            {"Falciforme ou curvada","Sickle-shaped or curved"},{"Com gancho","Hooked"},{"Filiforme","Filiform"},
            {"Helicoidal","Helical"},{"Assimétrica ou complexa","Asymmetric or complex"}};
        for(String[] pair:terms)shapes.put(pair[0].toLowerCase(Locale.ROOT),pair[1]);
    }
    static String display(int field,String raw,boolean english){
        if(!english||raw==null)return raw;
        if(field==7){
            if("Eosina-Nigrosina".equalsIgnoreCase(raw))return "Eosin-Nigrosin";
            if("Rosa Bengala".equalsIgnoreCase(raw))return "Rose Bengal";
        }
        if(field==9){
            if(raw.contains(", ")){
                String[] parts=raw.split(", ",-1);
                for(int i=0;i<parts.length;i++)parts[i]=display(field,parts[i],true);
                return String.join(", ",parts);
            }
            if(raw.endsWith(" / filiform"))return display(field,raw.substring(0,raw.length()-11),true)+" / filiform";
            return shapes.getOrDefault(raw.toLowerCase(Locale.ROOT),raw);
        }
        return raw;
    }
    static String spaces(String s){return s.trim().replaceAll("\\s+"," ");}
    static String fold(String s){
        return java.text.Normalizer.normalize(spaces(s),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);
    }
    static String stainKey(String text,String previous){
        text=spaces(text);
        for(String key:new String[]{SpeciesSettings.REFERENCE_STAIN,"Rosa Bengala"})
            if(key.equalsIgnoreCase(text)||display(7,key,true).equalsIgnoreCase(text))return key;
        return text;
    }
    static void configureStains(JComboBox<String> box){
        box.setRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus){
                return super.getListCellRendererComponent(list,display(7,(String)value,UiText.english),index,selected,focus);
            }
        });
        box.setEditor(new BasicComboBoxEditor(){
            String raw;
            @Override public void setItem(Object item){raw=item==null?"":item.toString();super.setItem(display(7,raw,UiText.english));}
            @Override public Object getItem(){return stainKey(editor.getText().trim(),raw);}
        });
    }
}
