package local.blackbox;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import me.videogamesm12.w2k.kernel.W2K;
import me.videogamesm12.w2k.kernel.module.*;
import me.videogamesm12.w2k.kernel.module.setting.*;
import me.videogamesm12.w2k.kernel.event.hud.ChatMessageAddedEvent;
import me.videogamesm12.w2k.supervisor.Supervisor;
import me.videogamesm12.w2k.supervisor.components.fantasia.*;
import me.videogamesm12.w2k.supervisor.components.fantasia.session.*;
import me.videogamesm12.w2k.supervisor.components.fantasia.event.*;
import com.google.common.eventbus.Subscribe;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static local.blackbox.Wire.*;
public final class Bridge implements ClientModInitializer,ISession {
 volatile Process child;
 volatile boolean stopped;
 final BlockingQueue<String> queue=new ArrayBlockingQueue<>(256);
 final Map<String,WModuleSetting<?,?>> settings=new LinkedHashMap<>();
 Server server;
 public void onInitializeClient(){
  ClientLifecycleEvents.CLIENT_STARTED.register(mc->Thread.ofPlatform().daemon().name("Blackbox Mac").start(this::start));
  ClientLifecycleEvents.CLIENT_STOPPING.register(mc->{stopped=true;if(child!=null)child.destroy();});
 }
 void start(){
  try{
   var path=FabricLoader.getInstance().getModContainer("blackbox_mac").orElseThrow().getOrigin().getPaths().getFirst();
   var pb=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),"-Xmx160m","-Xdock:name=Blackbox","-Dapple.awt.application.name=Blackbox","-cp",path.toString(),"local.blackbox.Panel");
   pb.redirectError(ProcessBuilder.Redirect.INHERIT);
   child=pb.start();
   if(stopped){child.destroy();return;}
   Thread.ofPlatform().daemon().name("Blackbox display").start(()->{
    try(var writer=child.outputWriter(UTF_8)){
     while(isConnected()){String line=queue.poll(1,TimeUnit.SECONDS);if(line!=null){writer.write(line);writer.newLine();writer.flush();}}
    }catch(Exception ignored){}
   });
   var val=W2K.getInstance().getVersionAbstractionLayer();
   try(var r=child.inputReader(UTF_8)){
    for(String line;(line=r.readLine())!=null;){
     String[] a=read(line);
     val.execute(()->{try{if(isConnected())handle(a);}catch(Exception|LinkageError e){W2K.getLogger().warn("Blackbox Mac action failed: "+a[0],e);send("error",e.toString());}});
    }
   }
  }catch(Exception e){W2K.getLogger().error("Blackbox companion failed",e);}
  finally{if(server!=null)server.removeSession(this);if(child!=null)child.destroy();}
 }
 public String getConnectionIdentifier(){return "Blackbox Mac";}
 public boolean isConnected(){return !stopped&&child!=null&&child.isAlive();}
 public void disconnect(boolean force){}
 public void sendMessage(String text){send("log",text);}
 void send(Object... a){if(isConnected())queue.offer(pack(a));}
 @Subscribe public void chat(ChatMessageAddedEvent e){
  if(isConnected())send("chat",W2K.getInstance().getVersionAbstractionLayer().text().adventureToString(e.getMessage(),false));
 }
 @SuppressWarnings({"unchecked","rawtypes"})
 void collect(List<String> rows,String prefix,Map<String,? extends WModuleSetting<?,?>> group){
  for(var s:group.values()){
   String name=prefix+s.getName();Object o=s.get();
   if(s instanceof SettingMapSetting map){collect(rows,name+" / ",map.get());continue;}
   String id=""+settings.size();settings.put(id,s);
   String value=o instanceof java.awt.Color c?String.format("%08X",c.getRGB()):o instanceof List list?String.join("\n",list):String.valueOf(o);
   rows.add(pack(id,name,s.getClass().getSimpleName(),value));
  }
 }
 @SuppressWarnings({"rawtypes","unchecked"})
 static void update(WModuleSetting s,String v){
  Object x=switch(s){
   case BooleanSetting b->Boolean.valueOf(v);
   case IntegerSetting i->Integer.valueOf(v.trim());
   case LongSetting l->Long.valueOf(v.trim());
   case ColorSetting c->new java.awt.Color(Integer.parseUnsignedInt(v.replace("#",""),16),v.replace("#","").length()>6);
   case StringListSetting l->new ArrayList<>(v.lines().toList());
   case FileSetting f->new File(v);
   case StringSetting t->v;
   default->throw new IllegalArgumentException("Unsupported setting");
  };
  s.set(x);
 }
 static String inventoryName(me.videogamesm12.w2k.kernel.abstraction.inventory.ItemStackInterface item,
                             java.util.function.Function<com.google.gson.JsonElement,String> decode){
  // W2K may fail to serialise a display component that includes hover data.
  try{
   if((Object)item instanceof net.minecraft.world.item.ItemStack stack){
    String nativeName=stack.getHoverName().getString();
    if(nativeName!=null&&!nativeName.isBlank())return nativeName;
   }
  }catch(RuntimeException ignored){}
  try{
   var json=item.w2k$name();
   if(json!=null&&!json.isJsonNull()){
    String name=decode.apply(json);
    if(name!=null&&!name.isBlank())return name;
   }
  }catch(RuntimeException ignored){}
  return Objects.toString(item.w2k$type(),"Unknown item");
 }
 static String moduleRow(Map.Entry<String,WModule> entry){
  WModule m=entry.getValue();
  return pack(entry.getKey(),m.getName(),"module",m.isEnabled(),m.getDescription());
 }
 static void toggle(WModuleManager mm,String id,boolean enabled){
  WModule m=mm.getModule(id);
  if(m==null)throw new IllegalArgumentException("Unknown module "+id+". Refresh the Modules tab.");
  m.setEnabled(enabled);
  if(m.isEnabled()!=enabled)throw new IllegalStateException("W2K declined the change to "+m.getName());
  mm.saveModules();
 }
 void handle(String[] a){
  var k=W2K.getInstance();var val=k.getVersionAbstractionLayer();var mm=k.getModuleManager();
  if(a[0].equals("hello")){
   W2K.getLogger().info("Blackbox Mac companion connected");
   W2K.getEventBus().register(this);
   send("log","W2K client commands in Minecraft: "+String.join(", ",k.getCommandManager().getCommandNames()));
   server=Fantasia.getInstance().getServer();
   if(server!=null){
    Supervisor.getEventBus().post(new SessionStartedPreSetupEvent(this));server.addSession(this);
    Supervisor.getEventBus().post(new SessionStartedEvent(this));
    send("log","Fantasia commands: "+String.join(", ",new TreeSet<>(server.getCommands().keySet())));
   }
   return;
  }
  if(a[0].equals("console")){
   if(server==null)throw new IllegalStateException("Console unavailable");
   var evt=new SessionPreProcessCommandEvent(this,a[1]);Supervisor.getEventBus().post(evt);
   if(!evt.isCancelled())server.execute(a[1],new CommandSender(this));return;
  }
  if(a[0].equals("say")){
   var net=val.networkHandler().orElseThrow(()->new IllegalStateException("Join a world first"));
   if(a[1].startsWith("/"))net.w2k$sendCommand(a[1].substring(1));else net.w2k$sendChatMessage(a[1]);return;
  }
  if(a[0].equals("toggle")){toggle(mm,a[1],Boolean.parseBoolean(a[2]));}
  if(a[0].equals("set")){update(Objects.requireNonNull(settings.get(a[1])),a[2]);mm.saveModules();}
  var rows=new ArrayList<String>();
  String tab=a[0].equals("get")?a[1]:"Modules";
  switch(tab){
   case "Modules"->{
    settings.clear();
    for(var entry:mm.getIdRegistry().entrySet()){
     var m=entry.getValue();
     rows.add(moduleRow(entry));
     collect(rows,"",m.getSettings());
    }
   }
   case "Players"->val.networkHandler().ifPresent(n->{for(var p:n.w2k$getOnlinePlayers())rows.add(pack(p.w2k$username(),p.w2k$latency(),p.w2k$gameMode(),p.w2k$uuid()));});
   case "Entities"->val.getLocalWorld().ifPresent(w->{for(var e:w.w2k$getEntities())rows.add(pack(e.w2k$id(),e.w2k$type(),e.w2k$internalName(),Math.floor(e.w2k$x()),Math.floor(e.w2k$y()),Math.floor(e.w2k$z())));});
   case "Blocks"->val.getLocalWorld().ifPresent(w->{for(var b:w.w2k$getBlockEntities())rows.add(pack(b.w2k$type(),b.w2k$x(),b.w2k$y(),b.w2k$z()));});
   case "Inventory"->val.getLocalPlayer().ifPresent(p->{for(var i:p.w2k$getInventory())if(i.w2k$isNotEmpty())rows.add(pack(i.w2k$location(),i.w2k$type(),i.w2k$count(),i.w2k$damage(),inventoryName(i,val.text()::jsonToString)));});
   case "Maps"->val.getLocalWorld().ifPresent(w->{for(var m:w.w2k$getMapStates().values())rows.add(pack(m.w2k$id(),m.w2k$dimension(),m.w2k$centerX(),m.w2k$centerZ(),m.w2k$scale(),m.w2k$locked()));});
   default->{return;}
  }
  send("rows",tab,String.join("\n",rows));
 }
}
