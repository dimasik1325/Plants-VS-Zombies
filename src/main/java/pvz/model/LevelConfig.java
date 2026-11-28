package pvz.model;

import java.util.List;

public class LevelConfig {
    public enum Mode {
        ADVENTURE,
        ENDLESS,
        BOWLING
    }

    public enum Theme {
        DAY("День — Передний двор"),
        NIGHT("Ночь — Кладбищенский газон"),
        DUSK("Сумерки — Огненный закат");

        public final String titleRu;

        Theme(String titleRu) {
            this.titleRu = titleRu;
        }
    }

    public final int id;
    public final String code;
    public final String titleRu;
    public final Mode mode;
    public final Theme theme;
    public final int startingSun;
    public final int totalWaves;
    public final List<Integer> flagWaves;
    public final int initialGraves;
    public final List<ZombieType> zombiePool;
    public final PlantType rewardPlant;
    public final String daveQuote;

    public LevelConfig(int id, String code, String titleRu, Mode mode, Theme theme,
                       int startingSun, int totalWaves, List<Integer> flagWaves,
                       int initialGraves, List<ZombieType> zombiePool,
                       PlantType rewardPlant, String daveQuote) {
        this.id = id;
        this.code = code;
        this.titleRu = titleRu;
        this.mode = mode;
        this.theme = theme;
        this.startingSun = startingSun;
        this.totalWaves = totalWaves;
        this.flagWaves = flagWaves;
        this.initialGraves = initialGraves;
        this.zombiePool = zombiePool;
        this.rewardPlant = rewardPlant;
        this.daveQuote = daveQuote;
    }

    public boolean isSkySunDropping() {
        return mode != Mode.BOWLING && theme != Theme.NIGHT;
    }

    public static final List<LevelConfig> ADVENTURE_LEVELS = List.of(
        new LevelConfig(
            1, "1-1", "Солнечное утро", Mode.ADVENTURE, Theme.DAY,
            150, 6, List.of(6), 0,
            List.of(ZombieType.NORMAL),
            PlantType.WALL_NUT,
            "Привет, сосед! Я — Безумный Дэйв! Сначала сажай Подсолнухи левее, а Горохострелы — перед ними!"
        ),
        new LevelConfig(
            2, "1-2", "Дорожные конусы", Mode.ADVENTURE, Theme.DAY,
            100, 8, List.of(8), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD),
            PlantType.CHERRY_BOMB,
            "Зомби надели конусы! Прикрывай стрелков Стеной-орехом и прячь Картофельные мины заранее!"
        ),
        new LevelConfig(
            3, "1-3", "Прыгуны на газоне", Mode.ADVENTURE, Theme.DAY,
            100, 10, List.of(5, 10), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER),
            PlantType.REPEATER,
            "Осторожно, прыгуны с шестом! Ставь перед ними Орех, замораживай Морозным горохом или встречай Вишней!"
        ),
        new LevelConfig(
            4, "1-4", "Железная осада", Mode.ADVENTURE, Theme.DAY,
            100, 12, List.of(6, 12), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD),
            PlantType.PUFF_SHROOM,
            "Зомби с вёдрами очень крепкие! Зубастик съедает их вместе с ведром за один укус — ваби-вабо!"
        ),
        new LevelConfig(
            5, "2-1", "Полночь и грибы", Mode.ADVENTURE, Theme.NIGHT,
            75, 11, List.of(6, 11), 4,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.NEWSPAPER),
            PlantType.JALAPENO,
            "Ночью солнце с неба не падает! Зато Грибы-пыхтелки бесплатны (0 солнца), а Солнцегрибы вырастают!"
        ),
        new LevelConfig(
            6, "2-2", "Свежая пресса", Mode.ADVENTURE, Theme.NIGHT,
            75, 13, List.of(7, 13), 5,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER),
            PlantType.MELON_PULT,
            "Из могил в большую волну вылезают зомби, а газетчик звереет без газеты! Держи Халапеньо наготове!"
        ),
        new LevelConfig(
            7, "3-1", "Сумеречный штурм", Mode.ADVENTURE, Theme.DUSK,
            125, 14, List.of(7, 14), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD, ZombieType.FOOTBALL),
            null,
            "Футбольные зомби несутся как локомотив! Арбузопульта и Морозный горох — лучшая комбинация!"
        ),
        new LevelConfig(
            8, "3-2", "Финал: Марш Гаргантюа!", Mode.ADVENTURE, Theme.DUSK,
            175, 16, List.of(5, 10, 16), 2,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null,
            "ГИГАНТСКИЙ ГАРГАНТЮА НА ПОДХОДЕ! Запаси Вишнёвые бомбы и Халапеньо — защити свои мозги любой ценой!"
        )
    );

    public static LevelConfig createEndless() {
        return new LevelConfig(
            101, "∞", "Бесконечное выживание", Mode.ENDLESS, Theme.DUSK,
            200, 999, List.of(), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER,
                    ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER, ZombieType.FOOTBALL, ZombieType.GARGANTUAR),
            null,
            "Бесконечные волны! Каждая пятая волна — штурм с флагом и боссами. Сколько волн выдержит твой сад?"
        );
    }

    public static LevelConfig createBowling() {
        return new LevelConfig(
            102, "B-1", "Мини-игра: Боулинг орехами!", Mode.BOWLING, Theme.DAY,
            0, 12, List.of(6, 12), 0,
            List.of(ZombieType.NORMAL, ZombieType.CONEHEAD, ZombieType.POLE_VAULTER, ZombieType.BUCKETHEAD, ZombieType.NEWSPAPER),
            null,
            "БОУЛИНГ ОРЕХАМИ! Ставь катящиеся орехи левее красной линии — рикошеты приносят двойное веселье!"
        );
    }
}
