package com.abhishekydv.arksurvival.tribes;

import com.abhishekydv.arksurvival.core.MinecraftARK;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.File;
import java.io.IOException;
import java.util.*;

/** Persistent first-pass tribe system. Only leaders may invite or remove members. */
public final class TribeManager {
    private static final long INVITE_LIFETIME_MILLIS = 86_400_000L;
    private static final class Tribe {
        final String id;
        final String name;
        UUID leader;
        final Set<UUID> members = new LinkedHashSet<>();
        Tribe(String id, String name, UUID leader) { this.id=id; this.name=name; this.leader=leader; members.add(leader); }
    }
    private record Invitation(String tribeId, long createdAt) {}
    private final MinecraftARK plugin;
    private final File file;
    private final Map<String, Tribe> tribes = new LinkedHashMap<>();
    private final Map<UUID, String> membership = new HashMap<>();
    private final Map<UUID, Invitation> invitations = new HashMap<>();

    public TribeManager(MinecraftARK plugin) {
        this.plugin=plugin; this.file=new File(plugin.getDataFolder(), "tribes.yml"); load();
    }
    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y=YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root=y.getConfigurationSection("tribes");
        if(root!=null) for(String id:root.getKeys(false)) {
            String base="tribes."+id+".";
            String raw=y.getString(base+"leader");
            if(raw==null) continue;
            try {
                UUID leader=UUID.fromString(raw);
                Tribe t=new Tribe(id,y.getString(base+"name","Tribe"),leader);
                for(String s:y.getStringList(base+"members")) try { t.members.add(UUID.fromString(s)); } catch(IllegalArgumentException ignored) {}
                tribes.put(id,t);
            } catch(IllegalArgumentException ignored) {}
        }
        ConfigurationSection pending=y.getConfigurationSection("invitations");
        if(pending!=null) for(String raw:pending.getKeys(false)) try {
            UUID player=UUID.fromString(raw);
            String tribe=y.getString("invitations."+raw+".tribe");
            long created=y.getLong("invitations."+raw+".created-at");
            if(tribe!=null && tribes.containsKey(tribe) && System.currentTimeMillis()-created<=INVITE_LIFETIME_MILLIS)
                invitations.put(player,new Invitation(tribe,created));
        } catch(IllegalArgumentException ignored) {}
        rebuildMembership();
    }
    private void rebuildMembership() {
        membership.clear();
        Iterator<Map.Entry<String, Tribe>> tribesIterator = tribes.entrySet().iterator();
        while (tribesIterator.hasNext()) {
            Tribe t = tribesIterator.next().getValue();
            // If corrupted data assigns one leader to multiple tribes, keep the first valid record.
            if (membership.containsKey(t.leader)) {
                tribesIterator.remove();
                continue;
            }
            t.members.add(t.leader);
            membership.put(t.leader, t.id);
            Iterator<UUID> membersIterator = t.members.iterator();
            while (membersIterator.hasNext()) {
                UUID member = membersIterator.next();
                if (member.equals(t.leader)) continue;
                if (membership.putIfAbsent(member, t.id) != null) membersIterator.remove();
            }
        }
    }
    private void save() {
        YamlConfiguration y=new YamlConfiguration();
        for(Tribe t:tribes.values()) {
            String b="tribes."+t.id+".";
            y.set(b+"name",t.name); y.set(b+"leader",t.leader.toString());
            y.set(b+"members",t.members.stream().map(UUID::toString).toList());
        }
        for(var e:invitations.entrySet()) {
            String b="invitations."+e.getKey()+".";
            y.set(b+"tribe",e.getValue().tribeId()); y.set(b+"created-at",e.getValue().createdAt());
        }
        try { if(!plugin.getDataFolder().exists()&&!plugin.getDataFolder().mkdirs()) throw new IOException("Cannot create data folder"); y.save(file); }
        catch(IOException ex) { plugin.getLogger().severe("Could not save tribes.yml: "+ex.getMessage()); }
    }
    private Tribe tribe(UUID id) { String key=membership.get(id); return key==null?null:tribes.get(key); }
    private void announce(Tribe t,String message) {
        for(UUID id:t.members) { Player p=Bukkit.getPlayer(id); if(p!=null) p.sendMessage(Component.text("[Tribe "+t.name+"] "+message)); }
    }
    public String create(Player p,String rawName) {
        if(membership.containsKey(p.getUniqueId())) return "You are already in a tribe. Leave it before creating another.";
        String name=rawName==null?"":rawName.trim();
        if(!name.matches("[A-Za-z0-9_]{3,16}")) return "Tribe name must be 3-16 characters using letters, numbers, or underscores.";
        if(tribes.values().stream().anyMatch(t->t.name.equalsIgnoreCase(name))) return "A tribe with that name already exists.";
        String id=UUID.randomUUID().toString(); Tribe t=new Tribe(id,name,p.getUniqueId());
        tribes.put(id,t); membership.put(p.getUniqueId(),id); save(); return "Tribe "+name+" created. You are its leader.";
    }
    public String invite(Player leader,Player target) {
        Tribe t=tribe(leader.getUniqueId());
        if(t==null) return "Create or join a tribe first.";
        if(!t.leader.equals(leader.getUniqueId())) return "Only the tribe leader can invite members.";
        if(leader.equals(target)) return "You cannot invite yourself.";
        if(membership.containsKey(target.getUniqueId())) return target.getName()+" is already in a tribe.";
        if(t.members.size() >= Math.max(2,plugin.getConfig().getInt("tribes.max-members",8))) return "Your tribe has reached its member limit.";
        invitations.put(target.getUniqueId(),new Invitation(t.id,System.currentTimeMillis())); save();
        target.sendMessage(Component.text("You are invited to tribe "+t.name+". Use /mark tribe accept."));
        return "Invitation sent to "+target.getName()+".";
    }
    public String accept(Player p) {
        UUID id=p.getUniqueId();
        if(membership.containsKey(id)) return "You are already in a tribe.";
        Invitation invite=invitations.remove(id);
        if(invite==null) return "You do not have a pending tribe invitation.";
        if(System.currentTimeMillis()-invite.createdAt()>INVITE_LIFETIME_MILLIS) { save(); return "That invitation has expired."; }
        Tribe t=tribes.get(invite.tribeId());
        if(t==null) { save(); return "That tribe no longer exists."; }
        if(t.members.size() >= Math.max(2,plugin.getConfig().getInt("tribes.max-members",8))) { save(); return "That tribe is full."; }
        t.members.add(id); membership.put(id,t.id); save(); announce(t,p.getName()+" joined the tribe.");
        return "You joined tribe "+t.name+".";
    }
    public String leave(Player p) {
        Tribe t=tribe(p.getUniqueId()); if(t==null) return "You are not in a tribe.";
        if(t.leader.equals(p.getUniqueId())) {
            if(t.members.size()>1) return "Leader cannot leave while members remain. Remove members first.";
            tribes.remove(t.id); membership.remove(p.getUniqueId()); save(); return "You disbanded tribe "+t.name+".";
        }
        t.members.remove(p.getUniqueId()); membership.remove(p.getUniqueId()); save(); announce(t,p.getName()+" left the tribe.");
        return "You left tribe "+t.name+".";
    }
    public String kick(Player leader,String targetName) {
        Tribe t=tribe(leader.getUniqueId()); if(t==null) return "You are not in a tribe.";
        if(!t.leader.equals(leader.getUniqueId())) return "Only the tribe leader can remove members.";
        Player target=Bukkit.getPlayerExact(targetName); if(target==null) return "That player must be online to be removed.";
        UUID id=target.getUniqueId();
        if(id.equals(t.leader)||!t.members.remove(id)) return "That player is not a member of your tribe.";
        membership.remove(id); save(); target.sendMessage(Component.text("You were removed from tribe "+t.name+"."));
        announce(t,target.getName()+" was removed from the tribe."); return "Removed "+target.getName()+".";
    }
    public String transferLeadership(Player leader, String targetName) {
        Tribe t=tribe(leader.getUniqueId());
        if(t==null) return "You are not in a tribe.";
        if(!t.leader.equals(leader.getUniqueId())) return "Only the current leader can transfer leadership.";
        Player target=Bukkit.getPlayerExact(targetName);
        if(target==null) return "The new leader must be online.";
        if(!t.members.contains(target.getUniqueId())) return "That player must already be in your tribe.";
        t.leader=target.getUniqueId(); save();
        announce(t,target.getName()+" is now the tribe leader.");
        return "Leadership transferred to "+target.getName()+".";
    }
    public String disband(Player leader) {
        Tribe t=tribe(leader.getUniqueId());
        if(t==null) return "You are not in a tribe.";
        if(!t.leader.equals(leader.getUniqueId())) return "Only the tribe leader can disband it.";
        for(UUID id:t.members) membership.remove(id);
        tribes.remove(t.id);
        invitations.entrySet().removeIf(e->e.getValue().tribeId().equals(t.id));
        save(); return "Tribe "+t.name+" has been disbanded.";
    }

    public String chat(Player sender, String message) {
        Tribe t=tribe(sender.getUniqueId());
        if(t==null) return "You are not in a tribe.";
        String clean=message==null?"":message.trim();
        if(clean.isEmpty()) return "Usage: /mark tribe chat <message>";
        String formatted="[Tribe Chat] "+sender.getName()+": "+clean;
        for(UUID id:t.members) { Player member=Bukkit.getPlayer(id); if(member!=null) member.sendMessage(Component.text(formatted)); }
        return null;
    }

    public String info(Player p) {
        Tribe t=tribe(p.getUniqueId()); if(t==null) return "You are not in a tribe.";
        List<String> names=t.members.stream().map(Bukkit::getOfflinePlayer).map(OfflinePlayer::getName)
                .filter(Objects::nonNull).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        String leader=Optional.ofNullable(Bukkit.getOfflinePlayer(t.leader).getName()).orElse("Unknown");
        return "Tribe: "+t.name+" | Leader: "+leader+" | Members ("+t.members.size()+"): "+String.join(", ",names);
    }
    public boolean sameTribe(UUID first, UUID second) {
        if (first == null || second == null) return false;
        String firstTribe = membership.get(first);
        return firstTribe != null && firstTribe.equals(membership.get(second));
    }

    public List<String> onlineMemberNames(Player p) {
        Tribe t=tribe(p.getUniqueId()); if(t==null)return List.of();
        return t.members.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).map(Player::getName).toList();
    }
}
