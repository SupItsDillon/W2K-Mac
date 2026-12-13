package local.blackbox;
import java.nio.file.*;
import java.time.Instant;
import java.lang.management.ManagementFactory;
import java.util.concurrent.atomic.AtomicLong;
import javax.swing.SwingUtilities;
final class PauseLog {
 static void watch(Thread ui){
  Thread.ofPlatform().daemon().name("Blackbox responsiveness").start(()->{
   try{
    Path file=Path.of("logs","blackbox-mac-timing.log");
    if(!Files.isDirectory(file.getParent())||Files.isSymbolicLink(file))return;
    AtomicLong ack=new AtomicLong();long tick=0,started=0,logged=0;
    for(;;){
     long now=System.nanoTime();
     if(ack.get()==tick){
      long id=++tick;started=now;
      SwingUtilities.invokeLater(()->ack.set(id));
     }
     long wait=(now-started)/1000000;
     if(logged==0||now-logged>(wait>=1500?3000000000L:60000000000L)){
      var r=Runtime.getRuntime();
      long gc=ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b->Math.max(0,b.getCollectionTime())).sum();
      String line=Instant.now()+" uiWaitMs="+wait+" heapMiB="+((r.totalMemory()-r.freeMemory())>>20)+" gcTotalMs="+gc;
      if(wait>=1500)line+=" "+ui.getState()+" "+java.util.Arrays.stream(ui.getStackTrace()).limit(8).map(f->f.getClassName()+"."+f.getMethodName()).toList();
      if(Files.isSymbolicLink(file))return;
      if(Files.exists(file)&&Files.size(file)>262144)Files.writeString(file,"",StandardOpenOption.TRUNCATE_EXISTING,LinkOption.NOFOLLOW_LINKS);
      Files.writeString(file,line+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND,LinkOption.NOFOLLOW_LINKS);logged=now;
     }
     Thread.sleep(750);
    }
   }catch(Exception ignored){}
  });
 }
}
