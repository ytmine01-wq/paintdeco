package io.github.ytmine01.paintdeco;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

final class PackBuilder {
    record Result(Path javaPack, String sha1, Path bedrockPack, Map<String,String> modelKeys) {}
    private final PaintDecoPlugin plugin;
    PackBuilder(PaintDecoPlugin plugin){this.plugin=plugin;}

    Result rebuild(Map<String,ImageRegistry.ImageInfo> images) throws Exception {
        Path root=plugin.getDataFolder().toPath().resolve("generated-packs");
        Path javaRoot=root.resolve("java-work");
        Path bedrockRoot=root.resolve("bedrock-work");
        deleteTree(javaRoot); deleteTree(bedrockRoot);
        Files.createDirectories(javaRoot); Files.createDirectories(bedrockRoot);
        Map<String,String> keys=modelKeys(images.keySet());
        writeJavaPack(javaRoot,images,keys);
        Path javaZip=root.resolve("PaintDeco-Java.zip"); Files.createDirectories(root);
        zipDirectory(javaRoot,javaZip);
        String hash=sha1(javaZip);
        Path bedrockZip=null;
        boolean geyserEnabled=plugin.getConfig().getBoolean("geyser.enabled",true);
        boolean forceBedrock=plugin.getConfig().getBoolean("geyser.force-generation",false);
        boolean geyserPresent=plugin.getServer().getPluginManager().isPluginEnabled("Geyser-Spigot")
                ||plugin.getServer().getPluginManager().isPluginEnabled("Geyser");
        if(geyserEnabled&&(geyserPresent||forceBedrock)){
            writeBedrockPack(bedrockRoot,images,keys);
            bedrockZip=root.resolve("PaintDeco-Bedrock.mcpack");
            Files.deleteIfExists(bedrockZip); zipDirectory(bedrockRoot,bedrockZip);
        }
        return new Result(javaZip,hash,bedrockZip,Map.copyOf(keys));
    }

    private void writeJavaPack(Path root,Map<String,ImageRegistry.ImageInfo> images,Map<String,String> keys) throws Exception {
        write(root.resolve("pack.mcmeta"),"{\\"pack\\":{\\"description\\":\\"PaintDeco framed image textures\\",\\"min_format\\":[97,1],\\"max_format\\":[97,1]}}");
        for(var entry:images.entrySet()){
            String id=entry.getKey(), key=keys.get(id);
            BufferedImage image=readImage(entry.getValue());
            Path texture=root.resolve("assets/paintdeco/textures/images/"+key+".png");
            Files.createDirectories(texture.getParent()); ImageIO.write(image,"png",texture.toFile());
            Path glass=root.resolve("assets/paintdeco/textures/glass/"+key+".png");
            Files.createDirectories(glass.getParent()); ImageIO.write(createGlassEdge(image.getWidth(),image.getHeight()),"png",glass.toFile());
            write(root.resolve("assets/paintdeco/items/images/"+key+".json"),
                    "{\\"model\\":{\\"type\\":\\"minecraft:model\\",\\"model\\":\\"paintdeco:item/images/"+key+"\\"}}");
            String model="{\\"textures\\":{\\"0\\":\\"paintdeco:images/"+key+"\\",\\"1\\":\\"minecraft:block/oak_planks\\",\\"2\\":\\"paintdeco:glass/"+key+"\\",\\"particle\\":\\"paintdeco:images/"+key+"\\"},"
                    +"\\"elements\\":["
                    +planeElement(8.03,"#1")+","
                    +planeElement(8.00,"#0")+","
                    +planeElement(7.97,"#2")
                    +"]}";
            write(root.resolve("assets/paintdeco/models/item/images/"+key+".json"),model);
        }
    }

    private static String planeElement(double z,String texture) {
        String from=String.format(Locale.ROOT,"%.3f",z);
        String to=String.format(Locale.ROOT,"%.3f",z+0.01);
        return "{\\"from\\":[0,0,"+from+"],\\"to\\":[16,16,"+to+"],\\"faces\\":{"
                +"\\"north\\":{\\"uv\\":[0,0,16,16],\\"texture\\":\\""+texture+"\\",\\"shade\\":false},"
                +"\\"south\\":{\\"uv\\":[0,0,16,16],\\"texture\\":\\""+texture+"\\",\\"shade\\":false}}}";
    }

    private static BufferedImage createGlassEdge(int width,int height) {
        BufferedImage glass=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        int edge=Math.max(1,Math.min(Math.min(width,height)/32,Math.max(1,Math.min(width,height)/3)));
        int soft=(210<<24)|(238<<16)|(238<<8)|238;
        int bright=(245<<24)|(255<<16)|(255<<8)|255;
        int subtle=(125<<24)|(205<<16)|(210<<8)|215;
        for(int y=0;y<height;y++) for(int x=0;x<width;x++) {
            int distance=Math.min(Math.min(x,y),Math.min(width-1-x,height-1-y));
            if(distance<edge) {
                boolean corner=(x<edge*2||x>=width-edge*2)&&(y<edge*2||y>=height-edge*2);
                glass.setRGB(x,y,corner?bright:(distance==0?subtle:soft));
            }
        }
        return glass;
    }

    private void writeBedrockPack(Path root,Map<String,ImageRegistry.ImageInfo> images,Map<String,String> keys) throws Exception {
        UUID header=UUID.nameUUIDFromBytes("paintdeco-bedrock-header".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        UUID module=UUID.nameUUIDFromBytes("paintdeco-bedrock-module".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        int[] version=bedrockVersion(images);
        String versionJson="["+version[0]+","+version[1]+","+version[2]+"]";
        write(root.resolve("manifest.json"),"{\"format_version\":2,\"header\":{\"name\":\"PaintDeco Images\",\"description\":\"Generated by PaintDeco\",\"uuid\":\""+header+"\",\"version\":"+versionJson+",\"min_engine_version\":[1,21,0]},\"modules\":[{\"type\":\"resources\",\"uuid\":\""+module+"\",\"version\":"+versionJson+"}]}");
        Map<String,Object> textures=new LinkedHashMap<>();
        Map<String,Object> mappings=new LinkedHashMap<>();
        List<Object> defs=new ArrayList<>();
        for(var entry:images.entrySet()){
            String id=entry.getKey(), key=keys.get(id), icon="paintdeco_"+key.replace('/','_');
            BufferedImage image=readImage(entry.getValue());
            Path texture=root.resolve("textures/items/"+key+".png"); Files.createDirectories(texture.getParent()); ImageIO.write(image,"png",texture.toFile());
            textures.put(icon,Map.of("textures","textures/items/"+key));
            Map<String,Object> options=Map.of("icon",icon,"creative_category","none");
            defs.add(Map.of("type","definition","model","paintdeco:images/"+key,
                    "bedrock_identifier","paintdeco:image_"+key.replace('/','_'),
                    "display_name","PaintDeco: "+id,"bedrock_options",options));
        }
        mappings.put("minecraft:paper",defs);
        write(root.resolve("textures/item_texture.json"),json(Map.of("resource_pack_name","PaintDeco Images","texture_name","atlas.items","texture_data",textures)));
        write(root.resolve("geyser_mappings.json"),json(Map.of("format_version",2,"items",mappings)));
    }

    private int[] bedrockVersion(Map<String,ImageRegistry.ImageInfo> images) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-1");
        for(var entry:images.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()){
            digest.update(entry.getKey().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            Path source=plugin.getDataFolder().toPath().resolve("images").resolve(entry.getValue().filename());
            digest.update(Files.readAllBytes(source));
        }
        byte[] hash=digest.digest();
        return new int[]{1,hash[0]&0xff,hash[1]&0xff};
    }

    private BufferedImage readImage(ImageRegistry.ImageInfo info) throws IOException {
        Path source=plugin.getDataFolder().toPath().resolve("images").resolve(info.filename());
        BufferedImage image=ImageIO.read(source.toFile());
        if(image==null) throw new IOException("Unsupported image: "+info.filename());
        return image;
    }
    private Map<String,String> modelKeys(Set<String> ids) throws Exception {
        Map<String,String> result=new LinkedHashMap<>(); Set<String> used=new HashSet<>();
        for(String id:ids){
            String key=id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._/-]","_");
            if(key.isBlank()||key.startsWith("/")||key.contains("..")) key="image";
            if(!used.add(key)){key=key+"_"+sha1(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)).substring(0,8);used.add(key);}
            result.put(id,key);
        }
        return result;
    }
    private static String json(Object value) {
        if(value instanceof Map<?,?> map){StringJoiner j=new StringJoiner(",","{","}");map.forEach((k,v)->j.add(json(String.valueOf(k))+":"+json(v)));return j.toString();}
        if(value instanceof List<?> list){StringJoiner j=new StringJoiner(",","[","]");list.forEach(v->j.add(json(v)));return j.toString();}
        if(value instanceof String s)return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n")+"\"";
        return String.valueOf(value);
    }
    private static void write(Path path,String text)throws IOException{Files.createDirectories(path.getParent());Files.writeString(path,text);}
    private static String sha1(Path path)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(path)));}
    private static String sha1(byte[] data)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));}
    private static void zipDirectory(Path source,Path target)throws IOException{
        try(ZipOutputStream out=new ZipOutputStream(Files.newOutputStream(target));var files=Files.walk(source)){
            for(Path file:files.filter(Files::isRegularFile).sorted(Comparator.comparing(path->source.relativize(path).toString())).toList()){
                ZipEntry entry=new ZipEntry(source.relativize(file).toString().replace(File.separatorChar,'/'));
                entry.setTime(0L);
                out.putNextEntry(entry);
                Files.copy(file,out);out.closeEntry();
            }
        }
    }
    private static void deleteTree(Path root)throws IOException{
        if(!Files.exists(root))return;
        try(var paths=Files.walk(root)){for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}
    }
}
