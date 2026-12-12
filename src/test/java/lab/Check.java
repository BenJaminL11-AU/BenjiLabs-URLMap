package lab;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.List;
import javax.imageio.ImageIO;
class Check {
 public static void main(String[] args)throws Exception {
   var hosts=List.of("i.imgur.com");
   Picture.check("https://example.org/image.png",hosts,true);
   for(String ip:List.of("127.0.0.1","10.0.0.1","192.168.1.1","169.254.169.254","::1","fd00::1")) assert !Picture.external(java.net.InetAddress.getByName(ip));
   assert Picture.external(java.net.InetAddress.getByName("8.8.8.8"));
   Picture.check("https://i.imgur.com/a.png?x=1",hosts,false);
   for(String bad:List.of("http://i.imgur.com","https://i.imgur.com.bad","https://localhost","https://user@i.imgur.com","https://i.imgur.com:81"))
     try {Picture.check(bad,hosts,false);throw new AssertionError();}catch(IllegalArgumentException ok){}
   for (String bad : List.of("https://127.0.0.1/a", "https://[::1]/a", "https://localhost/a",
                             "https://i.imgur.com/a#ignored", "https://example.org/"+"a".repeat(2048))) {
     try {Picture.check(bad,hosts,true);throw new AssertionError(bad);}catch(IllegalArgumentException ok){}
   }
   try {Picture.decode(new byte[2],"fit");throw new AssertionError();}catch(IOException ok){}
   var img=new BufferedImage(200,100,BufferedImage.TYPE_INT_RGB);
   var g=img.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,200,100);g.dispose();
   for(String fmt:List.of("png","jpeg","gif")){
     var bytes=new ByteArrayOutputStream();ImageIO.write(img,fmt,bytes);
     for(String mode:List.of("fit","crop","stretch")){
       var out=Picture.decode(bytes.toByteArray(),mode);
       assert out.getWidth()==128 && out.getHeight()==128;
       assert out.getRGB(64,64)==-1;
       assert (out.getRGB(0,0)==-1)!=mode.equals("fit");
     }
   }
   System.out.println("Passed");
 }
}
