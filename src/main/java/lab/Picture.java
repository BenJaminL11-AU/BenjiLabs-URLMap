package lab;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.*;
import java.util.List;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;
import okhttp3.*;

final class Picture {
    static URI check(String url, List<String> hosts, boolean allowAll) {
        if (url.length() > 2048) throw new IllegalArgumentException();
        URI u = URI.create(url);
        if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost()==null ||
            u.getUserInfo()!=null || u.getFragment()!=null ||
            u.getHost().contains(":") || u.getHost().matches("[0-9.]+") ||
            !u.getHost().contains(".") || (u.getPort()!=-1 && u.getPort()!=443) ||
            !allowAll && hosts.stream().noneMatch(u.getHost()::equalsIgnoreCase))
            throw new IllegalArgumentException();
        return u;
    }

    static boolean external(InetAddress ip) {
        if (ip.isAnyLocalAddress() || ip.isLoopbackAddress() || ip.isSiteLocalAddress()
            || ip.isLinkLocalAddress() || ip.isMulticastAddress()) return false;
        byte[] b=ip.getAddress();
        int a=b[0]&255, n=b[1]&255, t=b[2]&255;
        if (b.length==16) return (a&224)==32 && !(a==32 && (n==2 || n==1 && (t==0 || t==13)));
        return a>0 && a<224 && !(a==100 && n>=64 && n<=127)
            && !(a==192 && (n==0 || n==88 && t==99))
            && !(a==198 && (n==18 || n==19 || n==51 && t==100))
            && !(a==203 && n==0 && t==113);
    }

    // Return only checked addresses directly to the HTTP connection planner.
    static List<InetAddress> resolve(String host) throws UnknownHostException {
        var addresses=Dns.SYSTEM.lookup(host).stream().filter(Picture::external).toList();
        if (addresses.isEmpty()) throw new UnknownHostException();
        return addresses;
    }

    private static final OkHttpClient CLIENT=new OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY).dns(Picture::resolve).followRedirects(false)
        .callTimeout(20,java.util.concurrent.TimeUnit.SECONDS)
        .protocols(List.of(Protocol.HTTP_1_1)).build();

    static BufferedImage fetch(URI url, String mode) throws IOException {
        var request=new Request.Builder().url(url.toASCIIString()).header("User-Agent","BenjiLabs-URLMap/1.2.2").build();
        if (!request.url().host().equalsIgnoreCase(url.getHost())) throw new IOException("Invalid host");
        int limit=8388608;
        try (var response=CLIENT.newCall(request).execute()) {
            var body=response.body();
            if (response.code()!=200 || body==null || body.contentLength()>limit) throw new IOException();
            byte[] data=body.byteStream().readNBytes(limit+1);
            if (data.length>limit) throw new IOException();
            return decode(data,mode);
        }
    }

    static BufferedImage decode(byte[] data,String mode) throws IOException {
        try (var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers=ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw new IOException();
            var r=readers.next();
            try {
                if (!r.getFormatName().matches("(?i)png|jpeg|gif")) throw new IOException();
                r.setInput(in,true,true);
                int w=r.getWidth(0), h=r.getHeight(0);
                if (w<=0 || h<=0 || w>8192 || h>8192 || (long)w*h>16000000) throw new IOException();
                var src=r.read(0);
                var out=new BufferedImage(128,128,BufferedImage.TYPE_INT_RGB);
                var g=out.createGraphics();
                try {
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    double s=128.0/(mode.equals("crop")?Math.min(w,h):Math.max(w,h));
                    int x=mode.equals("stretch")?128:Math.max(1,(int)Math.round(w*s));
                    int y=mode.equals("stretch")?128:Math.max(1,(int)Math.round(h*s));
                    g.drawImage(src,(128-x)/2,(128-y)/2,x,y,null);
                } finally { g.dispose(); }
                return out;
            } finally { r.dispose(); }
        }
    }
}
