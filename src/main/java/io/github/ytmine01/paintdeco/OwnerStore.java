package io.github.ytmine01.paintdeco;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.*;

final class OwnerStore {
    record RemovedOwners(List<String> names) {}
    private final PaintDecoPlugin plugin;
    private final File file;
    private final Map<String, Map<UUID, String>> owners = new LinkedHashMap<>();
    private YamlConfiguration yaml = new YamlConfiguration();
    OwnerStore(PaintDecoPlugin plugin) { this.plugin=plugin; this.file=new File(plugin.getDataFolder(),"users.yml"); }

    synchronized void load() throws IOException {
        YamlConfiguration loaded=YamlConfiguration.loadConfiguration(file);
        Map<String,Map<UUID,String>> parsed=new LinkedHashMap<>();
        ConfigurationSection root=loaded.getConfigurationSection("images");
        if(root!=null) for(String storedKey:root.getKeys(false)) {
            String image=decodeImageKey(storedKey);
            ConfigurationSection section=root.getConfigurationSection(storedKey); if(section==null) continue;
            Map<UUID,String> entries=new LinkedHashMap<>();
            for(String key:section.getKeys(false)) try { entries.put(UUID.fromString(key),section.getString(key,key)); }
            catch(IllegalArgumentException ignored) { plugin.getLogger().warning("Invalid UUID in users.yml: "+key); }
            parsed.put(image,entries);
        }
        yaml=loaded; owners.clear(); owners.putAll(parsed);
    }
    synchronized Set<UUID> ownersOf(String image) { return Set.copyOf(owners.getOrDefault(image,Map.of()).keySet()); }
    synchronized Set<String> imageIds() { return Set.copyOf(owners.keySet()); }
    synchronized boolean add(String image,UUID uuid,String name) throws IOException {
        Map<UUID,String> next=new LinkedHashMap<>(owners.getOrDefault(image,Map.of()));
        if(next.containsKey(uuid)) return false;
        next.put(uuid,name); persistImage(image,next); owners.put(image,next); return true;
    }
    synchronized boolean remove(String image,UUID uuid) throws IOException {
        Map<UUID,String> current=owners.get(image); if(current==null||!current.containsKey(uuid)) return false;
        Map<UUID,String> next=new LinkedHashMap<>(current); next.remove(uuid); persistImage(image,next);
        if(next.isEmpty()) owners.remove(image); else owners.put(image,next); return true;
    }
    synchronized int setAll(List<String> ids,UUID uuid,String name,boolean add) throws IOException {
        Map<String,Map<UUID,String>> before=deepCopy(); int changed=0;
        for(String id:ids) {
            Map<UUID,String> entries=new LinkedHashMap<>(owners.getOrDefault(id,Map.of()));
            boolean didChange=add ? entries.put(uuid,name)==null : entries.remove(uuid)!=null;
            if(didChange) { if(entries.isEmpty()) owners.remove(id); else owners.put(id,entries); changed++; }
        }
        if(changed>0) try { persistAll(); } catch(IOException ex) { owners.clear(); owners.putAll(before); throw ex; }
        return changed;
    }
    synchronized RemovedOwners removeImage(String image) throws IOException {
        Map<UUID,String> removed=owners.get(image); if(removed==null||removed.isEmpty()) return new RemovedOwners(List.of());
        Map<UUID,String> copy=new LinkedHashMap<>(removed); if(!image.contains(".")) yaml.set("images."+image,null); yaml.set("images."+encodeImageKey(image),null); yaml.save(file); owners.remove(image);
        return new RemovedOwners(new ArrayList<>(copy.values()));
    }
    private Map<String,Map<UUID,String>> deepCopy() {
        Map<String,Map<UUID,String>> copy=new LinkedHashMap<>(); owners.forEach((id,e)->copy.put(id,new LinkedHashMap<>(e))); return copy;
    }
    private void persistImage(String image,Map<UUID,String> entries) throws IOException {
        String key=encodeImageKey(image); if(!image.contains(".")) yaml.set("images."+image,null); yaml.set("images."+key,null); entries.forEach((uuid,name)->yaml.set("images."+key+"."+uuid,name)); yaml.save(file);
    }
    private String encodeImageKey(String image) {
        return "b64_"+Base64.getUrlEncoder().withoutPadding().encodeToString(image.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    private String decodeImageKey(String key) {
        if(!key.startsWith("b64_")) return key;
        try { return new String(Base64.getUrlDecoder().decode(key.substring(4)),java.nio.charset.StandardCharsets.UTF_8); }
        catch(IllegalArgumentException ignored) { return key; }
    }
    private void persistAll() throws IOException {
        yaml.set("images",null); owners.forEach((id,e)->e.forEach((uuid,name)->yaml.set("images."+encodeImageKey(id)+"."+uuid,name))); yaml.save(file);
    }
}
