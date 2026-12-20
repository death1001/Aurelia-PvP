import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.util.zip.*;
import static org.objectweb.asm.Opcodes.*;
class Probe {
 static String tag;
 static InsnList log(String name,boolean value){
   var l=new InsnList();
   if(value)l.add(new InsnNode(DUP));
   l.add(new FieldInsnNode(GETSTATIC,"java/lang/System","out","Ljava/io/PrintStream;"));
   if(value)l.add(new InsnNode(SWAP));
   l.add(new LdcInsnNode(tag+name));
   if(value){
     l.add(new InsnNode(SWAP));
     l.add(new MethodInsnNode(INVOKESTATIC,"java/lang/Integer","toString","(I)Ljava/lang/String;"));
     l.add(new MethodInsnNode(INVOKEVIRTUAL,"java/lang/String","concat","(Ljava/lang/String;)Ljava/lang/String;"));
   }
   l.add(new MethodInsnNode(INVOKEVIRTUAL,"java/io/PrintStream","println","(Ljava/lang/String;)V"));
   return l;
 }
 static byte[] patch(byte[] b){
   ClassNode c=new ClassNode();new ClassReader(b).accept(c,0);
   tag="[SwordProbe] "+c.name+" ";
   for(var u:java.util.List.copyOf(c.methods))if(u.name.equals("usable")){
     var copy=new MethodNode(u.access,"probeUsable",u.desc,null,null);u.accept(copy);c.methods.add(copy);
     for(var i:copy.instructions.toArray())if(i instanceof MethodInsnNode a && a.name.equals("m_6117_"))copy.instructions.insert(i,log("usingItem=",true));
   }
   for(var m:c.methods){
     boolean server=m.name.equals("cast");
     if(!server&&!m.name.equals("press"))continue;
     var list=m.instructions;
     if(server){var start=new InsnList();start.add(new VarInsnNode(ILOAD,1));start.add(log("slot=",true));start.add(new InsnNode(POP));list.insert(start);}
     for(var i:list.toArray()){
       if(i instanceof MethodInsnNode a){
         if(a.name.equals("usable"))a.name="probeUsable";
         if(a.name.equals("sendToServer"))list.insert(i,log("sent",false));
         if(java.util.Set.of("probeUsable","isActive","canCast","holding","m_6117_").contains(a.name))list.insert(i,log((a.name.equals("m_6117_")?"usingItem":a.name)+"=",true));
       }
       if(server&&i.getOpcode()==LCMP)list.insert(i,log("deadlineCompare=",true));
       if(server&&i.getOpcode()==IRETURN)list.insertBefore(i,log("accepted=",true));
     }
   }
   var w=new ClassWriter(ClassWriter.COMPUTE_MAXS);c.accept(w);return w.toByteArray();
 }
 public static void main(String[] args)throws Exception{
   for(String f:args)try(var in=new ZipInputStream(new FileInputStream("../../mods/"+f));var out=new ZipOutputStream(new FileOutputStream(f))){
     for(ZipEntry e;(e=in.getNextEntry())!=null;){
       String n=e.getName();byte[] b=in.readAllBytes();
       if(n.endsWith("/client/Client.class")||n.endsWith("/Magic.class"))b=patch(b);
       out.putNextEntry(new ZipEntry(n));out.write(b);out.closeEntry();
     }
   }
 }
}

