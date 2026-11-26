package ym.ymchat.service.chat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatMuteServiceTest {

    @Test
    void persistsAndLoadsActiveMute() throws Exception {
        Path directory = Files.createTempDirectory("ymchat-mute-test");
        Path file = directory.resolve("muted-players.yml");
        UUID playerId = UUID.randomUUID();

        ChatMuteService writer = new ChatMuteService(file);
        writer.mute(playerId, "测试玩家", 60_000L, "刷屏", "管理员");
        writer.close();

        ChatMuteService reader = new ChatMuteService(file);
        assertTrue(reader.isMuted(playerId));
        assertTrue(reader.find(playerId).orElseThrow().reason().equals("刷屏"));
    }

    @Test
    void expiredMuteIsNotActive() throws Exception {
        Path directory = Files.createTempDirectory("ymchat-mute-expired-test");
        Path file = directory.resolve("muted-players.yml");
        UUID playerId = UUID.randomUUID();

        Files.writeString(
            file,
            "players:\n"
                + "  " + playerId + ":\n"
                + "    name: Test\n"
                + "    until: 1\n"
                + "    reason: reason\n"
                + "    operator: admin\n"
        );
        ChatMuteService service = new ChatMuteService(file);

        assertFalse(service.isMuted(playerId));
    }
}
