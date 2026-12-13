import java.nio.file.*;
import org.objectweb.asm.*;
class Fix implements Opcodes {
 public static void main(String[] args)throws Exception{
  ClassReader r=new ClassReader(Files.readAllBytes(Path.of("original.class")));
  ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
  r.accept(new ClassVisitor(ASM9,w){
   public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){
    MethodVisitor m=super.visitMethod(a,n,d,s,e);
    if(!n.equals("<init>")||!d.equals("()V"))return m;
    return new MethodVisitor(ASM9,m){
     public void visitInsn(int op){
      if(op==RETURN){
       mv.visitVarInsn(ALOAD,0);
       mv.visitMethodInsn(INVOKESTATIC,"java/util/Collections","emptyList","()Ljava/util/List;",false);
       mv.visitFieldInsn(PUTFIELD,r.getClassName(),"command","Ljava/util/List;");
      }
      super.visitInsn(op);
     }
    };
   }
  },0);
  Files.write(Path.of("fixed.class"),w.toByteArray());
 }
}
