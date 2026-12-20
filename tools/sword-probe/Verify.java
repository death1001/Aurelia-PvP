class Verify { public static void main(String[] args)throws Exception{
 for(String mod:new String[]{"eastaff","excalibur"})for(String c:new String[]{"client.Client","Magic"}){
 var k=Class.forName("pvp."+mod+"."+c,false,Verify.class.getClassLoader()); System.out.println(k+" "+k.getDeclaredMethods().length);
 }}}
