import javax.tools.*;
import java.util.*;
import java.nio.file.*;
import java.net.*;
import java.io.*;
import java.util.zip.*;
public class Build {
 static class Cls extends SimpleJavaFileObject {String n; byte[] b; Cls(String n,byte[] b){super(URI.create("mem:///"+n.replace('.','/')+".class"),Kind.CLASS);this.n=n;this.b=b;}public InputStream openInputStream(){return new ByteArrayInputStream(b);}}
 public static void main(String[] a)throws Exception{
 JavaCompiler c=ToolProvider.getSystemJavaCompiler(); StandardJavaFileManager std=c.getStandardFileManager(null,null,null); List<Cls> cls=new ArrayList<>();
 try(ZipInputStream z=new ZipInputStream(new FileInputStream(a[0]))){ZipEntry e;while((e=z.getNextEntry())!=null)if(e.getName().endsWith(".class"))cls.add(new Cls(e.getName().replace('/','.').replace(".class",""),z.readAllBytes()));}
 JavaFileManager fm=new ForwardingJavaFileManager<StandardJavaFileManager>(std){public Iterable<JavaFileObject> list(Location l,String p,Set<JavaFileObject.Kind> k,boolean r)throws IOException{if(l==StandardLocation.CLASS_PATH&&k.contains(JavaFileObject.Kind.CLASS)){List<JavaFileObject> out=new ArrayList<>();for(Cls x:cls)if(x.n.substring(0,x.n.lastIndexOf('.')).equals(p))out.add(x);return out;}return super.list(l,p,k,r);}public String inferBinaryName(Location l,JavaFileObject f){return f instanceof Cls?((Cls)f).n:super.inferBinaryName(l,f);}};
 List<File> src=new ArrayList<>();Files.walk(Paths.get(a[1])).filter(p->p.toString().endsWith(".java")).forEach(p->src.add(p.toFile()));
 boolean ok=c.getTask(null,fm,null,Arrays.asList("--release","8","-encoding","UTF-8","-d",a[2]),null,std.getJavaFileObjectsFromFiles(src)).call();System.exit(ok?0:1);
 }
}
