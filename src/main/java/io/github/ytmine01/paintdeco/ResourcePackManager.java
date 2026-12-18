package io.github.ytmine01.paintdeco;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import java.util.UUID;

final class ResourcePackManager {
    private final PaintDecoPlugin plugin;
    private final PackBuilder builder;
    private final BedrockPackInstaller bedrockInstaller;
    private PackBuilder.Result result;
    private boolean missingUrlWarned=false;

    ResourcePackManager(PaintDecoPlugin plugin){
        this.plugin=plugin;this.builder=new PackBuilder(plugin);this.bedrockInstaller=new BedrockPackInstaller(plugin);
    }
    void rebuild() throws Exception {
        result=builder.rebuild(plugin.images().snapshot());
        boolean geyser=bedrockInstaller.install(result);
        plugin.getLogger().info("Java resource pack generated: "+result.javaPack()+" (SHA-1 "+result.sha1()+")");
        if(geyser) plugin.getLogger().info("Bedrock resource pack and Geyser custom item mappings installed.");
        else plugin.getLogger().info("Bedrock pack generation skipped or exported for proxy Geyser; see the Bedrock integration log.");
    }
    PackBuilder.Result result(){return result;}
    void send(Player player){
        if(result==null)return;
        String url=plugin.getConfig().getString("resource-pack.url","").trim();
        if(url.isEmpty()){
            if(!missingUrlWarned){
                plugin.getLogger().warning("Java resource pack is generated but not sent: set resource-pack.url to a publicly reachable direct ZIP URL.");
                missingUrlWarned=true;
            }
            return;
        }
        try{
            boolean required=plugin.getConfig().getBoolean("resource-pack.required",false);
            player.setResourcePack(UUID.nameUUIDFromBytes("paintdeco-java-resource-pack".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                    url,result.sha1(),Component.text("PaintDeco image textures"),required);
        }catch(Exception ex){plugin.getLogger().warning("Could not send PaintDeco resource pack to "+player.getName()+": "+ex.getMessage());}
    }
    void sendOnline(){
        for(Player player:Bukkit.getOnlinePlayers())send(player);
    }
}
