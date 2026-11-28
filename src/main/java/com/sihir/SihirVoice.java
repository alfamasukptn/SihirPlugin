package com.sihir;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatApi;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerDisconnectedEvent;
import de.maxhenkel.voicechat.api.opus.OpusDecoder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Menangkap suara pemain lewat Simple Voice Chat dan mengenali nama skill dengan Vosk. */
public class SihirVoice implements VoicechatPlugin {
    private final SihirPlugin plugin;
    private VoicechatApi api;
    private volatile Model model;
    private final Map<String, String> phrases = new HashMap<>(); // kalimat -> id skill
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Sihir-Voice");
        t.setDaemon(true);
        return t;
    });

    private static final class State {
        final OpusDecoder decoder;
        final Recognizer rec;
        long lastTrigger = 0;
        State(OpusDecoder d, Recognizer r) { decoder = d; rec = r; }
        void close() { try { rec.close(); } catch (Throwable ignored) {} try { decoder.close(); } catch (Throwable ignored) {} }
    }

    private SihirVoice(SihirPlugin plugin) { this.plugin = plugin; }

    /** @return fungsi untuk mematikan modul voice, atau no-op jika gagal. */
    public static Runnable register(SihirPlugin plugin) {
        BukkitVoicechatService service = Bukkit.getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) {
            plugin.getLogger().warning("Layanan Simple Voice Chat tidak tersedia; voice dinonaktifkan.");
            return () -> {};
        }
        SihirVoice v = new SihirVoice(plugin);
        service.registerPlugin(v);
        return v::shutdown;
    }

    @Override public String getPluginId() { return "sihir"; }

    @Override
    public void initialize(VoicechatApi api) {
        this.api = api;
        buildPhrases();
        worker.submit(this::loadModel);
    }

    @Override
    public void registerEvents(EventRegistration reg) {
        reg.registerEvent(MicrophonePacketEvent.class, this::onMic);
        reg.registerEvent(PlayerDisconnectedEvent.class, ev -> {
            UUID id = ev.getPlayerUuid();
            worker.submit(() -> { State s = states.remove(id); if (s != null) s.close(); });
        });
    }

    private void buildPhrases() {
        phrases.clear();
        for (Skill s : plugin.skills().all()) {
            List<String> list = plugin.getConfig().getStringList("voice.phrases." + s.id);
            if (list.isEmpty()) list = List.of(s.displayName);
            for (String p : list) phrases.put(p.toLowerCase().trim(), s.id);
        }
    }

    private void loadModel() {
        File dir = new File(plugin.getDataFolder(), plugin.getConfig().getString("voice.model-path", "model"));
        if (!dir.isDirectory()) {
            plugin.getLogger().warning("Model Vosk tidak ditemukan di " + dir.getPath()
                    + ". Unduh model dari https://alphacephei.com/vosk/models lalu ekstrak ke folder itu.");
            return;
        }
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS);
            model = new Model(dir.getAbsolutePath());
            plugin.getLogger().info("Model suara dimuat. Ucapkan nama skill untuk memakainya.");
        } catch (Throwable t) {
            plugin.getLogger().log(Level.SEVERE, "Gagal memuat model Vosk", t);
        }
    }

    private String grammar() {
        StringBuilder sb = new StringBuilder("[");
        for (String p : phrases.keySet()) sb.append('"').append(p.replace("\"", "")).append("\",");
        sb.append("\"[unk]\"]");
        return sb.toString();
    }

    private void onMic(MicrophonePacketEvent e) {
        if (model == null) return;
        VoicechatConnection c = e.getSenderConnection();
        if (c == null || !(c.getPlayer().getPlayer() instanceof Player p)) return;
        if (plugin.books().cached(p.getUniqueId()).isEmpty()) return; // tanpa buku, suara diabaikan
        byte[] opus = e.getPacket().getOpusEncodedData();
        UUID id = p.getUniqueId();
        worker.submit(() -> process(p, id, opus));
    }

    private void process(Player p, UUID id, byte[] opus) {
        Model m = model;
        if (m == null) return;
        try {
            State st = states.get(id);
            if (st == null) {
                st = new State(api.createDecoder(), new Recognizer(m, 16000.0f, grammar()));
                states.put(id, st);
            }
            if (opus == null || opus.length == 0) { // pemain berhenti bicara
                handle(p, st, text(st.rec.getFinalResult(), "text"));
                st.decoder.resetState();
                return;
            }
            byte[] pcm16k = down(st.decoder.decode(opus));
            if (st.rec.acceptWaveForm(pcm16k, pcm16k.length)) {
                handle(p, st, text(st.rec.getResult(), "text"));
            } else {
                String part = text(st.rec.getPartialResult(), "partial");
                if (phrases.containsKey(part)) { // respons lebih cepat tanpa menunggu jeda
                    handle(p, st, part);
                    st.rec.reset();
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Error pemrosesan suara", t);
        }
    }

    private void handle(Player p, State st, String said) {
        String id = phrases.get(said);
        if (id == null) return;
        long now = System.currentTimeMillis();
        if (now - st.lastTrigger < 1000) return;
        st.lastTrigger = now;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            if (!plugin.books().has(p, id)) {
                p.sendActionBar(Component.text("Kamu belum punya buku skill itu", NamedTextColor.RED));
                return;
            }
            plugin.skills().cast(p, id);
        });
    }

    /** 48 kHz -> 16 kHz (rata-rata 3 sampel), keluaran 16-bit little-endian. */
    private static byte[] down(short[] pcm) {
        int n = pcm.length / 3;
        byte[] out = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            int s = (pcm[3 * i] + pcm[3 * i + 1] + pcm[3 * i + 2]) / 3;
            out[2 * i] = (byte) (s & 0xff);
            out[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        return out;
    }

    private static String text(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1).trim().toLowerCase() : "";
    }

    public void shutdown() {
        worker.submit(() -> {
            states.values().forEach(State::close);
            states.clear();
            if (model != null) model.close();
        });
        worker.shutdown();
    }
}
