package local.blackbox;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.table.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.blackbox.Wire.*;
public class Panel {
 final JTabbedPane tabs=new JTabbedPane();
 final JLabel status=new JLabel("Connecting to Minecraft…");
 final JPanel modules=new JPanel();
 final Map<String,JTable> tables=new HashMap<>();
 final JTextArea log=new JTextArea(),chat=new JTextArea();
 final JCheckBox live=new JCheckBox("Live updates",true);
 final JScrollPane scroll=new JScrollPane(modules);
 JFrame frame;
 boolean busy;
 final Feed messages=new Feed(),output=new Feed();
 final BlockingQueue<String> outgoing=new ArrayBlockingQueue<>(32);
 final AtomicReference<Batch> pending=new AtomicReference<>();
 final AtomicReference<String> problem=new AtomicReference<>();
 final Map<String,String> last=new ConcurrentHashMap<>();
 record Batch(String tab,String raw,java.util.List<String[]> rows){}
 long requested;
 void send(Object... args){
  if(!outgoing.offer(pack(args))){busy=false;status.setText("Connection busy. Request not sent. Please retry.");}
 }
 void writeLoop(){
  try{while(true){System.out.println(outgoing.take());if(System.out.checkError())return;}}
  catch(InterruptedException e){Thread.currentThread().interrupt();}
 }
 void accept(String[] a){
  switch(a[0]){
   case "chat"->messages.add(a[1]);
   case "log"->output.add(a[1]);
   case "error"->{problem.set(a[1]);output.add(a[1]);}
   case "rows"->{
    String old=last.get(a[1]);
    if(a[2].equals(old))pending.set(new Batch(a[1],old,null));
    else pending.set(new Batch(a[1],a[2],a[2].lines().map(Wire::read).toList()));
   }
  }
 }
 void drain(){
  Batch b=pending.getAndSet(null);
  if(b!=null)apply(b);
  String err=problem.getAndSet(null);
  if(err!=null){busy=false;status.setText(err);}
  if(frame!=null&&frame.getState()==Frame.ICONIFIED)return;
  switch(selected()){
   case "Chat"->messages.paintInto(chat);
   case "Console"->output.paintInto(log);
  }
 }

 static JButton button(String name,Runnable action){JButton b=new JButton(name);b.addActionListener(e->action.run());return b;}
 String selected(){return tabs.getTitleAt(tabs.getSelectedIndex());}
 void table(String name,String... header){
  JTable t=new JTable(new Snapshot(header));
  t.setRowHeight(25);t.setShowGrid(false);t.setFillsViewportHeight(true);
  var sorter=new TableRowSorter<javax.swing.table.TableModel>(t.getModel());
  for(int i=0;i<header.length;i++)sorter.setComparator(i,String.CASE_INSENSITIVE_ORDER);
  t.setRowSorter(sorter);
  t.setDefaultRenderer(String.class,new DefaultTableCellRenderer(){
   public void setText(String text){putClientProperty("html.disable",Boolean.TRUE);super.setText(text);}
  });
  tables.put(name,t);tabs.addTab(name,new JScrollPane(t));
 }
 void console(String title,JTextArea area,boolean isChat){
  JPanel p=new JPanel(new BorderLayout(5,6));p.setBorder(BorderFactory.createEmptyBorder(8,8,8,8));
  area.setEditable(false);area.setFont(new Font(Font.MONOSPACED,0,13));area.setLineWrap(false);
  p.add(new JScrollPane(area));
  JTextField input=new JTextField();JPanel bar=new JPanel(new BorderLayout(5,0));bar.add(input);
  Runnable act=()->{String s=input.getText().strip();if(s.isEmpty())return;
   if(!isChat){output.add("> "+s);}
   send(isChat?"say":"console",s);input.setText("");};
  input.addActionListener(e->act.run());bar.add(button(isChat?"Send to server":"Run locally",act),BorderLayout.EAST);
  p.add(bar,BorderLayout.SOUTH);p.add(new JLabel(isChat?"Messages and /commands go to the current Minecraft server.":"W2K Fantasia console   •   Type help to list commands."),BorderLayout.NORTH);
  tabs.addTab(title,p);
 }
 void request(){String tab=selected();if(busy&&System.nanoTime()-requested>8000000000L)busy=false;if(!busy&&(tab.equals("Modules")||tables.containsKey(tab))){busy=true;requested=System.nanoTime();send("get",tab);}}
 void layout(){
  modules.setLayout(new BoxLayout(modules,BoxLayout.Y_AXIS));scroll.getVerticalScrollBar().setUnitIncrement(22);
  tabs.addTab("Modules",scroll);table("Players","Username","Ping (ms)","Mode","UUID");table("Entities","ID","Type","Name","X","Y","Z");table("Blocks","Block entity","X","Y","Z");table("Inventory","Slot","Item","Count","Damage","Name");table("Maps","ID","Dimension","X","Z","Scale","Locked");
  console("Console",log,false);console("Chat",chat,true);
 }
 void open(){
  layout();frame=new JFrame("Blackbox  •  W2K for Mac");
  frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
  frame.addWindowListener(new WindowAdapter(){public void windowClosing(WindowEvent e){frame.setState(Frame.ICONIFIED);}});
  JPanel top=new JPanel(new BorderLayout());top.setBorder(BorderFactory.createEmptyBorder(9,16,7,12));
  JLabel title=new JLabel("W2K   /   Blackbox");title.setFont(title.getFont().deriveFont(Font.BOLD,18f));top.add(title);
  JPanel tools=new JPanel(new FlowLayout(FlowLayout.RIGHT,5,0));tools.add(live);tools.add(button("Refresh",()->{busy=false;request();}));top.add(tools,BorderLayout.EAST);
  frame.add(top,BorderLayout.NORTH);frame.add(tabs);status.setBorder(BorderFactory.createEmptyBorder(8,16,12,12));frame.add(status,BorderLayout.SOUTH);
  frame.setSize(940,610);frame.setMinimumSize(new Dimension(650,370));frame.setLocationByPlatform(true);
  tabs.addChangeListener(e->{busy=false;request();});frame.setVisible(true);
  new javax.swing.Timer(2000,e->{if(live.isSelected()&&frame.getState()!=Frame.ICONIFIED&&tables.containsKey(selected()))request();}).start();
  new javax.swing.Timer(180,e->drain()).start();
  Thread.ofPlatform().daemon().name("Companion output").start(this::writeLoop);
  PauseLog.watch(Thread.currentThread());
  send("hello");request();
 }
 void edit(String[] r){
  String v=r[3];
  if(r[2].equals("ColorSetting")){
   Color color=JColorChooser.showDialog(frame,r[1],new Color(Integer.parseUnsignedInt(v,16),true));
   if(color==null)return;v=v.substring(0,2)+String.format("%06X",color.getRGB()&0xffffff);
  }else if(r[2].equals("StringListSetting")){
   JTextArea lines=new JTextArea(v,12,40);
   if(JOptionPane.showConfirmDialog(frame,new JScrollPane(lines),r[1]+" (one per line)",JOptionPane.OK_CANCEL_OPTION)!=0)return;
   v=lines.getText();
  }else if(r[2].equals("FileSetting")){
   JFileChooser chooser=new JFileChooser();chooser.setSelectedFile(new File(v));
   if(chooser.showDialog(frame,"Select")!=JFileChooser.APPROVE_OPTION)return;v=chooser.getSelectedFile().getPath();
  }else{v=JOptionPane.showInputDialog(frame,r[1],v);if(v==null)return;}
  send("set",r[0],v);
 }
 void module(String[] r){
  boolean mod=r[2].equals("module");
  JPanel line=new JPanel(new BorderLayout(10,0));line.setBorder(BorderFactory.createEmptyBorder(mod?10:2,mod?12:40,3,14));
  line.setMaximumSize(new Dimension(Integer.MAX_VALUE,mod?52:36));
  if(mod||r[2].equals("BooleanSetting")){
   JCheckBox b=new JCheckBox(r[1],Boolean.parseBoolean(r[3]));
   if(mod){b.setFont(b.getFont().deriveFont(Font.BOLD,15f));b.setToolTipText(r[4]);JLabel desc=new JLabel(r[4]);desc.setToolTipText(r[4]);line.add(desc);}
   b.addActionListener(e->{boolean target=b.isSelected();b.setSelected(!target);send(mod?"toggle":"set",r[0],target);});line.add(b,BorderLayout.WEST);
  }else{
   line.add(new JLabel(r[1]),BorderLayout.WEST);String text=r[3].replace("\n",", ");JLabel value=new JLabel(text.length()>65?text.substring(0,65)+"…":text,SwingConstants.RIGHT);line.add(value);
   line.add(button("Edit…",()->edit(r)),BorderLayout.EAST);
  }
  modules.add(line);
 }
 void receive(String[] a){
  accept(a);drain();messages.paintInto(chat);output.paintInto(log);
 }
 void apply(Batch batch){
    String tab=batch.tab();
    if(!selected().equals(tab))return;
    busy=false;
    var rows=batch.rows();
    if(rows==null)return;
    int count=rows.size();
    if(tab.equals("Modules")){
     int pos=scroll.getVerticalScrollBar().getValue();modules.removeAll();count=0;
     for(String[] r:rows){module(r);if(r[2].equals("module"))count++;}
     modules.add(Box.createVerticalGlue());modules.revalidate();modules.repaint();SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(pos));
    }else{
     JTable t=tables.get(tab);Snapshot model=(Snapshot)t.getModel();
     int sel=t.getSelectedRow();Object key=sel<0?null:t.getValueAt(sel,0);
     model.replace(rows);
     if(key!=null)for(int i=0;i<t.getRowCount();i++)if(key.equals(t.getValueAt(i,0))){t.setRowSelectionInterval(i,i);break;}
    }
    last.put(tab,batch.raw());
    status.setText("Connected    •    "+tab+"   "+count+(count==0?"    •    No data in the current world":""));
 }
 public static void main(String[] args)throws Exception{
  Panel[] ref=new Panel[1];SwingUtilities.invokeAndWait(()->{ref[0]=new Panel();ref[0].open();});Panel panel=ref[0];
  try(var input=new BufferedReader(new InputStreamReader(System.in,UTF_8))){
   for(String s;(s=input.readLine())!=null;){String[] a=read(s);panel.accept(a);}
  }finally{System.exit(0);}
 }
}
