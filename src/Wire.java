package local.blackbox;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
final class Wire {
 static String pack(Object... fields){
  StringJoiner s=new StringJoiner("|");
  for(Object f:fields)s.add(Base64.getEncoder().encodeToString(String.valueOf(f).getBytes(UTF_8)));
  return s.toString();
 }
 static String[] read(String s){
  String[] parts=s.split("[|]",-1);
  for(int i=0;i<parts.length;i++)parts[i]=new String(Base64.getDecoder().decode(parts[i]),UTF_8);
  return parts;
 }
}
