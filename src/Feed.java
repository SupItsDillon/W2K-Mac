package local.blackbox;
import java.util.*;
import javax.swing.*;
import javax.swing.text.DefaultCaret;
final class Feed {
 static final int LIMIT=48000;
 private final ArrayDeque<String> recent=new ArrayDeque<>();
 private int size,unread;
 private boolean reset;
 synchronized void add(String s){
  int pos=Math.max(0,s.length()-4096);
  if(pos>0&&Character.isLowSurrogate(s.charAt(pos)))pos++;
  String line=s.substring(pos)+"\n";
  recent.addLast(line);size+=line.length();unread+=line.length();
  if(size>LIMIT){while(size>LIMIT*3/4)size-=recent.removeFirst().length();reset=true;}
  if(reset)unread=size;
 }
 synchronized int size(){return size;}
 void paintInto(JTextArea area){
  String text;boolean rebuild;
  synchronized(this){
   if(unread==0)return;
   rebuild=reset;
   if(rebuild)text=String.join("",recent);
   else{
    var it=recent.descendingIterator();var chunk=new ArrayDeque<String>();
    while(unread>0&&it.hasNext()){String line=it.next();chunk.addFirst(line);unread-=line.length();}
    text=String.join("",chunk);
   }
   unread=0;reset=false;
  }
  boolean follow=area.getCaretPosition()==area.getDocument().getLength()&&area.getSelectionStart()==area.getSelectionEnd();
  if(rebuild)area.setText(text);else area.append(text);
  if(follow)area.setCaretPosition(area.getDocument().getLength());
 }
}
