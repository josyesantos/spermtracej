package spermtracej.v088test;

import java.awt.*;
import java.time.*;
import java.time.format.*;
import java.util.Locale;
import javax.swing.*;

final class CollectionCalendar {
    static DateTimeFormatter format(Locale locale){
        return DateTimeFormatter.ofPattern("dd/MM/uuuu",locale)
            .withResolverStyle(ResolverStyle.STRICT);
    }
    static boolean valid(String text,Locale locale){
        try{LocalDate.parse(text,format(locale));return true;}catch(DateTimeException ex){return false;}
    }
    static void pick(JComboBox<String> input,Locale locale){
        DateTimeFormatter fmt=format(locale);
        String current=String.valueOf(input.getEditor().getItem());
        LocalDate initial=valid(current,locale)?LocalDate.parse(current,fmt):LocalDate.now();
        JPopupMenu popup=new JPopupMenu();
        class Month extends JPanel {
            YearMonth month=YearMonth.from(initial);
            void draw(){
                removeAll();setLayout(new BorderLayout());
                JPanel header=new JPanel();JButton prev=new JButton("‹"),next=new JButton("›");
                prev.addActionListener(e->{month=month.minusMonths(1);draw();});
                next.addActionListener(e->{month=month.plusMonths(1);draw();});
                header.add(prev);header.add(new JLabel(month.format(DateTimeFormatter.ofPattern("MMMM uuuu",locale))));header.add(next);
                add(header,BorderLayout.NORTH);JPanel days=new JPanel(new GridLayout(0,7));
                for(DayOfWeek d:DayOfWeek.values())days.add(new JLabel(d.getDisplayName(TextStyle.SHORT,locale),SwingConstants.CENTER));
                for(int i=1;i<month.atDay(1).getDayOfWeek().getValue();i++)days.add(new JLabel());
                for(int i=1;i<=month.lengthOfMonth();i++){
                    LocalDate date=month.atDay(i);JButton day=new JButton(String.valueOf(i));
                    day.setMargin(new Insets(2,4,2,4));day.addActionListener(e->{input.setSelectedItem(date.format(fmt));popup.setVisible(false);});days.add(day);
                }
                add(days);revalidate();repaint();popup.pack();
            }
        }
        Month view=new Month();popup.add(view);view.draw();popup.show(input,0,input.getHeight());
    }
}
