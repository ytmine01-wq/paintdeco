package io.github.ytmine01.paintdeco;

import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;
import java.util.*;

final class PlacedImageStore {
    record Placement(UUID entityId,String imageId,UUID ownerId,UUID worldId,int chunkX,int chunkZ,boolean removed) {}
    private final PaintDecoPlugin plugin;
    private final File file;
    private final Map<UUID,Placement> placements=new LinkedHashMap<>();
    private YamlConfiguration yaml=new YamlConfiguration();
    PlacedImageStore(PaintDecoPlugin plugin){this.plugin=plugin;this.file=new File(plugin.getDataFolder(),"placements.yml");}
    synchronized void load() throws IOException{
        YamlConfiguration loaded=YamlConfiguration.loadConfiguration(file);
        Map<UUID,Placement> parsed=new LinkedHashMap<>();
        var root=loaded.getConfigurationSection("placements");
        if(root!=null)for(String key:root.getKeys(false))try{
            UUID entity=UUID.fromString(key),world=UUID.fromString(root.getString(key+".world"));
            String image=root.getString(key+".image");
            UUID owner=UUID.fromString(root.getString(key+".owner"));
            parsed.put(entity,new Placement(entity,image,owner,world,root.getInt(key+".chunk-x"),root.getInt(key+".chunk-z"),root.getBoolean(key+".removed",false)));
        }catch(Exception ex){plugin.getLogger().warning("Invalid placement record: "+key);}
        yaml=loaded;placements.clear();placements.putAll(parsed);
    }
    synchronized void add(Entity entity,String image,UUID owner)throws IOException{
        Placement p=new Placement(entity.getUniqueId(),image,owner,entity.getWorld().getUID(),entity.getLocation().getChunk().getX(),entity.getLocation().getChunk().getZ(),false);
        placements.put(p.entityId(),p);save();
    }
    synchronized void remove(UUID id)throws IOException{if(placements.remove(id)!=null)save();}
    synchronized void markImageRemoved(String image)throws IOException{
        boolean changed=false;
        for(Placement p:new ArrayList<>(placements.values()))if(p.imageId().equals(image)&&!p.removed()){
            placements.put(p.entityId(),new Placement(p.entityId(),p.imageId(),p.ownerId(),p.worldId(),p.chunkX(),p.chunkZ(),true));changed=true;
        }
        if(changed)save();
    }
    synchronized boolean contains(UUID id){return placements.containsKey(id);}
    synchronized boolean isRemoved(UUID id){Placement p=placements.get(id);return p!=null&&p.removed();}
    synchronized List<Placement> all(){return List.copyOf(placements.values());}
    synchronized void reconcileChunk(World world,int x,int z){
        for(Placement p:new ArrayList<>(placements.values())){
            if(p.worldId().equals(world.getUID())&&p.chunkX()==x&&p.chunkZ()==z){
                Entity entity=world.getEntity(p.entityId());
                if(entity==null||!entity.isValid())placements.remove(p.entityId());
            }
        }
        try{save();}catch(IOException ex){plugin.getLogger().severe("Could not reconcile placement data: "+ex.getMessage());}
    }
    private void save()throws IOException{
        yaml.set("placements",null);
        for(Placement p:placements.values()){
            String path="placements."+p.entityId();
            yaml.set(path+".image",p.imageId());yaml.set(path+".owner",p.ownerId().toString());
            yaml.set(path+".world",p.worldId().toString());yaml.set(path+".chunk-x",p.chunkX());yaml.set(path+".chunk-z",p.chunkZ());
            yaml.set(path+".removed",p.removed());
        }
        yaml.save(file);
    }
}
