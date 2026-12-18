package io.github.ytmine01.paintdeco;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.List;

public final class PaintDecoPlugin extends JavaPlugin {
    private ImageRegistry imageRegistry;
    private OwnerStore ownerStore;
    private PlacedImageStore placedImageStore;
    private PlacementListener placementListener;
    private ResourcePackManager resourcePackManager;

    @Override public void onEnable() {
        try {
            if(!getDataFolder().exists()&&!getDataFolder().mkdirs()) throw new IllegalStateException("Could not create plugin data directory");
            saveDefaultConfig();
            imageRegistry=new ImageRegistry(this);
            ownerStore=new OwnerStore(this);
            placedImageStore=new PlacedImageStore(this);
            ownerStore.load();
            placedImageStore.load();
            imageRegistry.reload();
            cleanupRemovedImages();
            placementListener=new PlacementListener(this);
            resourcePackManager=new ResourcePackManager(this);
            resourcePackManager.rebuild();
            getServer().getPluginManager().registerEvents(placementListener,this);
            Bukkit.getScheduler().runTaskLater(this,resourcePackManager::sendOnline,20L);
            getLogger().info("PaintDeco enabled. Images: "+imageRegistry.size()+", saved placements: "+placedImageStore.all().size());
        } catch(Exception ex) {
            getLogger().severe("PaintDeco could not initialize safely: "+ex.getMessage());
            ex.printStackTrace();
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if(!command.getName().equalsIgnoreCase("paintdeco")) return false;
        if(!sender.hasPermission("paintdeco.command")) { sender.sendMessage("§c명령어 사용 권한이 없습니다."); return true; }
        if(args.length==0||args[0].equalsIgnoreCase("help")) {
            sender.sendMessage("§ePaintDeco §7/paintdeco reload [images]");
            sender.sendMessage("§e/paintdeco give <player> <image>");
            sender.sendMessage("§e/paintdeco owner add|remove <player> <image>");
            sender.sendMessage("§e/paintdeco owner list <player> | addall|removeall <player> | unassigned");
            return true;
        }
        try {
            if(args[0].equalsIgnoreCase("reload")) {
                if(args.length>1&&args[1].equalsIgnoreCase("images")) {
                    imageRegistry.reload();
                    cleanupRemovedImages();
                    resourcePackManager.rebuild();
                    resourcePackManager.sendOnline();
                    sender.sendMessage("§a이미지 및 리소스팩을 다시 생성했습니다. 등록: "+imageRegistry.size());
                } else {
                    reloadConfig();
                    ownerStore.load();
                    imageRegistry.reload();
                    cleanupRemovedImages();
                    resourcePackManager.rebuild();
                    resourcePackManager.sendOnline();
                    sender.sendMessage("§a설정, 소유권, 이미지 및 리소스팩을 다시 불러왔습니다.");
                }
                return true;
            }
            if(args[0].equalsIgnoreCase("give")&&args.length==3) {
                Player target=Bukkit.getPlayerExact(args[1]);
                if(target==null) { sender.sendMessage("§c접속 중인 플레이어를 찾을 수 없습니다."); return true; }
                String id=imageRegistry.snapshot().keySet().stream().filter(k->k.equalsIgnoreCase(stripExtension(args[2]))).findFirst().orElse(null);
                if(id==null) { sender.sendMessage("§c이미지를 찾을 수 없습니다: "+args[2]); return true; }
                var item=placementListener.createImageItem(id);
                var leftovers=target.getInventory().addItem(item);
                leftovers.values().forEach(stack->target.getWorld().dropItemNaturally(target.getLocation(),stack));
                sender.sendMessage("§a"+target.getName()+"에게 이미지 설치 아이템을 지급했습니다: "+id);
                target.sendMessage("§a이미지 설치 아이템을 받았습니다. 블록 면을 우클릭해 설치하세요.");
                return true;
            }
            if(args[0].equalsIgnoreCase("owner")) return handleOwner(sender,args);
        } catch(Exception ex) {
            sender.sendMessage("§c작업 실패: "+ex.getMessage());
            getLogger().severe("Command failed: "+ex);
            ex.printStackTrace();
            return true;
        }
        sender.sendMessage("§c잘못된 명령어입니다. /paintdeco help");
        return true;
    }

    private void cleanupRemovedImages() throws Exception {
        java.util.Set<String> missing=new java.util.HashSet<>();
        for(PlacedImageStore.Placement placement:placedImageStore.all())
            if(!imageRegistry.snapshot().containsKey(placement.imageId())) missing.add(placement.imageId());
        for(String id:missing) placedImageStore.markImageRemoved(id);
        for(PlacedImageStore.Placement placement:placedImageStore.all()) if(placement.removed()) {
            org.bukkit.entity.Entity entity=Bukkit.getEntity(placement.entityId());
            if(entity!=null) { entity.remove(); placedImageStore.remove(placement.entityId()); }
            // Unloaded chunks retain a tombstone and are cleaned on ChunkLoadEvent.
        }
    }

    private boolean handleOwner(CommandSender sender,String[] args) throws Exception {
        if(args.length==2&&args[1].equalsIgnoreCase("unassigned")) {
            List<String> ids=imageRegistry.unassigned(ownerStore);
            sender.sendMessage("§e소유권 미지정 이미지 ("+ids.size()+")");
            ids.forEach(id->sender.sendMessage("§7- "+id));
            return true;
        }
        if(args.length==3&&args[1].equalsIgnoreCase("list")) {
            OfflinePlayer target=resolvePlayer(args[2]);
            String name=target.getName()==null?args[2]:target.getName();
            sender.sendMessage("§e"+name+" 소유 이미지:");
            int count=0;
            for(ImageRegistry.ImageInfo img:imageRegistry.snapshot().values()) if(ownerStore.ownersOf(img.id()).contains(target.getUniqueId())) {
                sender.sendMessage("§7- "+img.filename());count++;
            }
            if(count==0)sender.sendMessage("§7소유한 이미지가 없습니다.");
            return true;
        }
        if(args.length==3&&(args[1].equalsIgnoreCase("addall")||args[1].equalsIgnoreCase("removeall"))) {
            OfflinePlayer target=resolvePlayer(args[2]);
            String name=target.getName()==null?args[2]:target.getName();
            int changed=ownerStore.setAll(imageRegistry.snapshot().keySet().stream().toList(),target.getUniqueId(),name,args[1].equalsIgnoreCase("addall"));
            sender.sendMessage("§a"+changed+"개 이미지의 소유권을 변경했습니다.");
            return true;
        }
        if(args.length==4&&(args[1].equalsIgnoreCase("add")||args[1].equalsIgnoreCase("remove"))) {
            String requested=stripExtension(args[3]);
            String id=imageRegistry.snapshot().keySet().stream().filter(k->k.equalsIgnoreCase(requested)).findFirst().orElse(null);
            if(id==null){sender.sendMessage("§c이미지를 찾을 수 없습니다: "+args[3]);return true;}
            OfflinePlayer target=resolvePlayer(args[2]);
            String name=target.getName()==null?args[2]:target.getName();
            boolean changed=args[1].equalsIgnoreCase("add")?ownerStore.add(id,target.getUniqueId(),name):ownerStore.remove(id,target.getUniqueId());
            sender.sendMessage(changed?"§a소유권을 변경했습니다.":"§e변경 사항이 없습니다.");
            return true;
        }
        sender.sendMessage("§c사용법: /paintdeco owner add|remove <player> <image>");
        return true;
    }

    private OfflinePlayer resolvePlayer(String name) {
        OfflinePlayer online=Bukkit.getPlayerExact(name);
        return online!=null?online:Bukkit.getOfflinePlayer(name);
    }
    private String stripExtension(String value) {
        int dot=value.lastIndexOf('.');
        return dot>0?value.substring(0,dot):value;
    }
    ImageRegistry images(){return imageRegistry;}
    OwnerStore owners(){return ownerStore;}
    PlacedImageStore placements(){return placedImageStore;}
    PackBuilder.Result packResult(){return resourcePackManager.result();}
    ResourcePackManager resourcePacks(){return resourcePackManager;}
}
