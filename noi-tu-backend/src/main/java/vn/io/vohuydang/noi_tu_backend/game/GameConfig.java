package vn.io.vohuydang.noi_tu_backend.game;

import java.util.Random;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import vn.io.vohuydang.noi_tu_backend.dictionary.Dictionary;

@Configuration
class GameConfig {

    @Bean
    EasyBot easyBot(Dictionary dictionary) {
        return new EasyBot(dictionary, new Random());
    }

    @Bean
    HardBot hardBot(Dictionary dictionary) {
        return new HardBot(dictionary, new Random());
    }

    /** Runs bot moves and turn timers. Each task is short (one synchronized game action), so two threads are plenty. */
    @Bean
    ThreadPoolTaskScheduler gameScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("game-");
        return scheduler;
    }
}
