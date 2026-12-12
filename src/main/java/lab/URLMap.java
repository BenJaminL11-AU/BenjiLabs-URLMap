package lab;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.nio.file.Files;
import java.util.*;
import javax.imageio.ImageIO;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.server.MapInitializeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.map.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class URLMap extends JavaPlugin implements Listener {
    private UpdateChecker updates;
    private static void message(CommandSender sender, String text) {
        sender.sendMessage(net.kyori.adventure.text.Component.text("[BenjiLabs | URLMap] ",
                net.kyori.adventure.text.format.NamedTextColor.AQUA)
                .append(net.kyori.adventure.text.Component.text(text, net.kyori.adventure.text.format.NamedTextColor.GRAY)));
    }

    private final Set<UUID> busy=new HashSet<>();
    private final Map<UUID,Long> nextRequest = new HashMap<>();
    private File folder;

    @Override public void onEnable() {
        xyz.benjilabs.suite.LegacyData.importOnce(getDataFolder().toPath(), "URLMap", getLogger());
        saveDefaultConfig();
        if (!getConfig().contains("updates.enabled", true) || !getConfig().contains("show-load-message", true) || !getConfig().contains("cooldown-seconds", true)) {
            getConfig().options().copyDefaults(true);
            saveConfig();
        }
        folder=new File(getDataFolder(),"maps");
        if (!folder.isDirectory() && !folder.mkdirs()) throw new IllegalStateException("Cannot create maps folder");
        Bukkit.getPluginManager().registerEvents(this,this);
        updates = new UpdateChecker(this);
        Bukkit.getPluginManager().registerEvents(updates, this);
        updates.start();
    }

    @Override public void onDisable() {
        if (updates != null) updates.stop();
    }

    @EventHandler public void restore(MapInitializeEvent event) {
        var view=event.getMap();
        File file=new File(folder,view.getId()+".png");
        if (!file.isFile()) return;
        try {
            var image=ImageIO.read(file);
            if (image==null) throw new IOException();
            attach(view,image);
        } catch (IOException e) { getLogger().warning("Cannot read "+file); }
    }

    private void attach(MapView view,BufferedImage image) {
        for (var renderer:new ArrayList<>(view.getRenderers())) view.removeRenderer(renderer);
        view.setTrackingPosition(false);
        view.setLocked(true);
        view.addRenderer(new MapRenderer(false) {
            private boolean drawn;
            @Override public void render(MapView map,MapCanvas canvas,Player player) {
                if (!drawn) {
                    canvas.drawImage(0,0,image);
                    drawn=true;
                }
            }
        });
    }

    private boolean ready(Player p) {
        var item=p.getInventory().getItemInMainHand();
        if (item.getType()==Material.MAP && item.getAmount()==1) return true;
        message(p, "Hold exactly one empty map in your main hand.");
        return false;
    }

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if (args.length>0 && args[0].equalsIgnoreCase("allowall")) {
            if (!sender.hasPermission("urlmap.admin")) {
                message(sender, "You need urlmap.admin.");
                return true;
            }
            if (args.length==2 && args[1].matches("(?i)on|off")) {
                getConfig().set("allow-all",args[1].equalsIgnoreCase("on"));
                saveConfig();
            } else if (args.length!=1) {
                message(sender, "Use /urlmap allowall [on|off]");
                return true;
            }
            message(sender, "Public HTTPS hosts: "+(getConfig().getBoolean("allow-all")?"all allowed":"trusted list only"));
            return true;
        }
        if (!(sender instanceof Player p)) { message(sender, "Run this in game."); return true; }
        String mode=args.length==2?args[1].toLowerCase(Locale.ROOT):"fit";
        if (args.length<1 || args.length>2 || !mode.matches("fit|crop|stretch")) return false;
        if (!ready(p)) return true;
        URI uri;
        try { uri=Picture.check(args[0],getConfig().getStringList("hosts"),getConfig().getBoolean("allow-all")); }
        catch (IllegalArgumentException e) {
            message(p, "Use a direct HTTPS link. Operators can check /urlmap allowall.");
            return true;
        }
        UUID id=p.getUniqueId();
        long now = System.nanoTime();
        nextRequest.values().removeIf(deadline -> now - deadline >= 0);
        if (nextRequest.containsKey(id)) {
            message(p, "Please wait before requesting another map.");
            return true;
        }
        if (busy.size()>=2 || !busy.add(id)) { message(p, "Download busy. Try again shortly."); return true; }
        int seconds = Math.clamp(getConfig().getInt("cooldown-seconds", 10), 0, 3600);
        if (seconds > 0) nextRequest.put(id, now + seconds * 1_000_000_000L);
        int slot = p.getInventory().getHeldItemSlot();
        var original = p.getInventory().getItemInMainHand().clone();
        message(p, "Downloading image. Keep holding the empty map.");
        Bukkit.getScheduler().runTaskAsynchronously(this,()->{
            BufferedImage result;
            try { result=Picture.fetch(uri,mode); }
            catch (Exception e) { result=null; }
            BufferedImage image=result;
            if (isEnabled()) Bukkit.getScheduler().runTask(this,()->{
                busy.remove(id);
                if (!p.isOnline() || !p.hasPermission("urlmap.create")) return;
                if (image==null) {
                    message(p, "Download failed. Use a direct PNG, JPEG or GIF under 8 MiB and 16 MP. Redirects are blocked.");
                    return;
                }
                if (slot != p.getInventory().getHeldItemSlot() || !original.equals(p.getInventory().getItemInMainHand())) {
                    message(p, "Your selected map changed. No item was consumed.");
                    return;
                }
                var view=Bukkit.createMap(p.getWorld());
                var item=new ItemStack(Material.FILLED_MAP);
                var meta=(MapMeta)item.getItemMeta();
                meta.setMapView(view);
                item.setItemMeta(meta);
                try {
                    var bytes=new ByteArrayOutputStream();
                    ImageIO.write(image,"png",bytes);
                    Files.write(new File(folder,view.getId()+".png").toPath(),bytes.toByteArray(),
                        java.nio.file.StandardOpenOption.CREATE_NEW);
                } catch (IOException ex) {
                    getLogger().warning(ex.toString());
                    message(p, "Could not save the image. Your empty map was kept.");
                    return;
                }
                attach(view,image);
                p.getInventory().setItemInMainHand(item);
                message(p, "Image saved to map #"+view.getId()+".");
            });
        });
        return true;
    }
}
