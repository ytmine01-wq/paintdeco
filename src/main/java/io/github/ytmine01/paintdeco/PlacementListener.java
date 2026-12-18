package io.github.ytmine01.paintdeco;

import org.bukkit.*;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;
import java.io.IOException;
import java.util.UUID;

final class PlacementListener implements Listener {
    private final PaintDecoPlugin plugin;
    private final NamespacedKey imageKey, ownerKey, placedKey;
    PlacementListener(PaintDecoPlugin plugin) {
        this.plugin=plugin;
        imageKey=new NamespacedKey(plugin,"image_id");
        ownerKey=new NamespacedKey(plugin,"placed_by");
        placedKey=new NamespacedKey(plugin,"placed_image");
    }

    ItemStack createImageItem(String id) {
        ImageRegistry.ImageInfo info=plugin.images().snapshot().get(id);
        if(info==null) return null;
        String model=plugin.packResult().modelKeys().get(id);
        ItemStack item=new ItemStack(Material.PAPER);
        ItemMeta meta=item.getItemMeta();
        meta.setItemModel(new NamespacedKey("paintdeco","images/"+model));
        meta.getPersistentDataContainer().set(imageKey,PersistentDataType.STRING,id);
        meta.displayName(net.kyori.adventure.text.Component.text("PaintDeco: "+id));
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin,()->plugin.resourcePacks().send(event.getPlayer()),20L);
    }

    @EventHandler(ignoreCancelled=true)
    public void onUse(PlayerInteractEvent event) {
        if(event.getHand()!=EquipmentSlot.HAND || event.getAction()!=Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand=event.getItem();
        if(hand==null||!hand.hasItemMeta()) return;
        String id=hand.getItemMeta().getPersistentDataContainer().get(imageKey,PersistentDataType.STRING);
        if(id==null) return;
        event.setCancelled(true);
        Player player=event.getPlayer();
        if(!plugin.images().snapshot().containsKey(id)) { player.sendMessage("§c이 이미지는 더 이상 등록되어 있지 않습니다."); return; }
        if(!canBuild(player,id)) { player.sendMessage("§c이 이미지의 설치 권한이 없습니다."); return; }
        if(plugin.owners().ownersOf(id).isEmpty()) plugin.getLogger().warning("Unassigned image '"+id+"' was placed by "+player.getName()+". Assign an owner with /paintdeco owner add.");
        BlockFace face=event.getBlockFace();
        Vector normal=face.getDirection();
        Location location=event.getClickedBlock().getLocation().add(.5,.5,.5).add(normal.clone().multiply(.501));
        float yaw=(float)Math.toDegrees(Math.atan2(-normal.getX(),normal.getZ()));
        float pitch=(float)-Math.toDegrees(Math.asin(normal.getY()));
        ImageRegistry.ImageInfo info=plugin.images().snapshot().get(id);
        double height=plugin.getConfig().getDouble("display.height-blocks",1.0);
        double ratio=(double)info.width()/Math.max(1,info.height());
        ItemStack displayItem=createImageItem(id);
        if(displayItem==null) return;
        ItemDisplay display=null;
        try {
            display=location.getWorld().spawn(location,ItemDisplay.class,entity->{
                entity.setItemStack(displayItem);
                entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                entity.setRotation(yaw,pitch);
                entity.setBillboard(Display.Billboard.FIXED);
                entity.setPersistent(true);
                entity.setInvulnerable(false);
                entity.setSilent(true);
                entity.setShadowRadius(0);
                entity.setViewRange(1.0f);
                entity.setTransformation(new Transformation(new Vector3f(0,0,0),new AxisAngle4f(),new Vector3f((float)(height*ratio),(float)height,1f),new AxisAngle4f()));
                entity.getPersistentDataContainer().set(imageKey,PersistentDataType.STRING,id);
                entity.getPersistentDataContainer().set(ownerKey,PersistentDataType.STRING,player.getUniqueId().toString());
                entity.getPersistentDataContainer().set(placedKey,PersistentDataType.BYTE,(byte)1);
            });
            plugin.placements().add(display,id,player.getUniqueId());
            if(player.getGameMode()!=GameMode.CREATIVE) {
                ItemStack current=player.getInventory().getItemInMainHand();
                if(current.getAmount()<=1) player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
                else current.setAmount(current.getAmount()-1);
            }
            player.sendMessage("§a이미지 '"+id+"' 을(를) 설치했습니다.");
        } catch(Exception ex) {
            if(display!=null) display.remove();
            player.sendMessage("§c이미지 설치에 실패했습니다: "+ex.getMessage());
            plugin.getLogger().severe("Could not place image "+id+": "+ex);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if(!(event.getEntity() instanceof ItemDisplay display)) return;
        String id=display.getPersistentDataContainer().get(imageKey,PersistentDataType.STRING);
        Byte marker=display.getPersistentDataContainer().get(placedKey,PersistentDataType.BYTE);
        if(id==null||marker==null) return;
        event.setCancelled(true);
        if(!(event.getDamager() instanceof Player player)) return;
        if(!canBreak(player,id)) { player.sendMessage("§c이 이미지의 파괴 권한이 없습니다."); return; }
        try {
            plugin.placements().remove(display.getUniqueId());
            display.remove();
            player.sendMessage("§a설치된 이미지를 제거했습니다. 원본 파일과 소유권 정보는 유지됩니다.");
        } catch(IOException ex) {
            player.sendMessage("§c설치 데이터 저장에 실패하여 파괴를 취소했습니다.");
            plugin.getLogger().severe("Could not remove placement record: "+ex.getMessage());
        }
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        for(Entity entity:event.getChunk().getEntities()) {
            if(!(entity instanceof ItemDisplay display)) continue;
            String id=display.getPersistentDataContainer().get(imageKey,PersistentDataType.STRING);
            Byte marker=display.getPersistentDataContainer().get(placedKey,PersistentDataType.BYTE);
            String owner=display.getPersistentDataContainer().get(ownerKey,PersistentDataType.STRING);
            if(id==null||marker==null||owner==null||plugin.placements().contains(display.getUniqueId())) continue;
            try { plugin.placements().add(display,id,UUID.fromString(owner)); }
            catch(Exception ex) { plugin.getLogger().severe("Could not persist placement during chunk unload: "+ex.getMessage()); }
        }
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for(Entity entity:event.getChunk().getEntities()) {
            if(!(entity instanceof ItemDisplay display)) continue;
            String id=display.getPersistentDataContainer().get(imageKey,PersistentDataType.STRING);
            Byte marker=display.getPersistentDataContainer().get(placedKey,PersistentDataType.BYTE);
            if(id!=null&&marker!=null&&(plugin.placements().isRemoved(display.getUniqueId())||!plugin.images().snapshot().containsKey(id))) {
                display.remove();
                try { plugin.placements().remove(display.getUniqueId()); }
                catch(IOException ex) { plugin.getLogger().severe("Could not clean stale placement: "+ex.getMessage()); }
            }
        }
        plugin.placements().reconcileChunk(event.getWorld(),event.getChunk().getX(),event.getChunk().getZ());
    }

    private boolean canBuild(Player player,String id) {
        return player.hasPermission("paintdeco.build")||plugin.owners().ownersOf(id).isEmpty()||plugin.owners().ownersOf(id).contains(player.getUniqueId());
    }
    private boolean canBreak(Player player,String id) {
        return player.hasPermission("paintdeco.break")||plugin.owners().ownersOf(id).isEmpty()||plugin.owners().ownersOf(id).contains(player.getUniqueId());
    }
}
