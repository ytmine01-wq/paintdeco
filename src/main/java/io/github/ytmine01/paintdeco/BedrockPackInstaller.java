package io.github.ytmine01.paintdeco;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import java.io.IOException;
import java.nio.file.*;
import java.util.logging.Level;

final class BedrockPackInstaller {
    private final PaintDecoPlugin plugin;
    BedrockPackInstaller(PaintDecoPlugin plugin){this.plugin=plugin;}

    boolean install(PackBuilder.Result result)throws IOException{
        if(!plugin.getConfig().getBoolean("geyser.enabled",true)||result.bedrockPack()==null){
            plugin.getLogger().info("Geyser not detected or integration disabled; Bedrock pack generation skipped.");
            return false;
        }
        Path output=plugin.getDataFolder().toPath().resolve("bedrock");
        Path localMappings=output.resolve("custom_mappings");
        Files.createDirectories(localMappings);
        Files.copy(result.bedrockPack(),output.resolve("PaintDeco.mcpack"),StandardCopyOption.REPLACE_EXISTING);
        Path generatedMapping=result.bedrockPack().getParent().resolve("bedrock-work/geyser_mappings.json");
        Files.copy(generatedMapping,localMappings.resolve("PaintDeco.json"),StandardCopyOption.REPLACE_EXISTING);

        Plugin geyser=plugin.getServer().getPluginManager().getPlugin("Geyser-Spigot");
        if(geyser==null||!geyser.isEnabled())geyser=plugin.getServer().getPluginManager().getPlugin("Geyser");
        if(geyser==null||!geyser.isEnabled()){
            plugin.getLogger().warning("Bedrock pack generated locally for proxy Geyser. Copy bedrock/PaintDeco.mcpack into the proxy Geyser packs folder and bedrock/custom_mappings/PaintDeco.json into its custom_mappings folder, then reload/restart Geyser.");
            return false;
        }
        Path data=geyser.getDataFolder().toPath();
        Path packs=data.resolve("packs"), mappings=data.resolve("custom_mappings");
        Files.createDirectories(packs);Files.createDirectories(mappings);
        Files.copy(result.bedrockPack(),packs.resolve("PaintDeco.mcpack"),StandardCopyOption.REPLACE_EXISTING);
        Files.copy(generatedMapping,mappings.resolve("PaintDeco.json"),StandardCopyOption.REPLACE_EXISTING);
        Path config=data.resolve("config.yml");
        if(Files.exists(config)){
            YamlConfiguration geyserConfig=YamlConfiguration.loadConfiguration(config.toFile());
            if(!geyserConfig.getBoolean("gameplay.enable-custom-content",true))
                plugin.getLogger().warning("Geyser gameplay.enable-custom-content is false. Enable it and restart/reload Geyser.");
        }
        plugin.getLogger().warning("PaintDeco Bedrock pack and item mappings copied to Geyser. Reload/restart Geyser for them to be loaded and sent to Bedrock clients.");
        plugin.getLogger().warning("Geyser does not natively render Java ItemDisplay entities; Bedrock world display also requires a compatible display-entity bridge extension.");
        return true;
    }
}
