package konok.kg.konok.config;

import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Place;
import konok.kg.konok.entity.Region;
import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.repository.GuideProfileRepository;
import konok.kg.konok.repository.PlaceRepository;
import konok.kg.konok.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import static konok.kg.konok.entity.Region.BATKEN;
import static konok.kg.konok.entity.Region.CHUY;
import static konok.kg.konok.entity.Region.ISSYK_KUL;
import static konok.kg.konok.entity.Region.JALAL_ABAD;
import static konok.kg.konok.entity.Region.NARYN;
import static konok.kg.konok.entity.Region.OSH;
import static konok.kg.konok.entity.Region.TALAS;

/**
 * Тестовые данные для демо. Запускается при старте приложения,
 * но только если база пустая: повторный запуск ничего не дублирует.
 *
 * Гиды и заведения с promoted = true вымышленные, остальные места реальные
 * (координаты приблизительные, для маркеров на карте этого достаточно).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final GuideProfileRepository guideRepository;
    private final PlaceRepository placeRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Тестовые данные уже есть, сидер пропущен");
            return;
        }
        seedUsersAndGuides();
        seedPlaces();
        log.info("Тестовые данные загружены: {} пользователей, {} гидов, {} мест",
                userRepository.count(), guideRepository.count(), placeRepository.count());
    }

    private void seedUsersAndGuides() {
        userRepository.save(new User("Анна", "tourist@konok.kg", Role.TOURIST));

        // Нарын: 4 гида. Для запроса «5 дней, $600, Нарын» проходят первые три,
        // а Бакыт ($140 x 5 = $700) нет. Так на демо видно, что фильтр по бюджету работает.
        guide("Азамат Токтогулов", "guide@konok.kg", NARYN, "horses,yurts", "ru,en,ky", 80, 4.8, 23,
                "+996 700 100 101",
                "Конные туры к озеру Сон-Куль с ночёвками в юртах у чабанов. 12 лет в седле, знает каждую тропу Нарына.");
        guide("Нурлан Абдыкадыров", "nurlan@konok.kg", NARYN, "trekking,yurts,photo", "ru,ky", 60, 4.6, 14,
                "+996 700 100 102",
                "Пешие походы по Нарыну и Таш-Рабату, рассветы над Сон-Кулём для фотографов. Бюджетные маршруты.");
        guide("Айгуль Сыдыкова", "aigul@konok.kg", NARYN, "culture,food,yurts", "ru,en,de", 110, 4.9, 31,
                "+996 700 100 103",
                "Этнотуры: мастер-классы по войлоку и шырдакам, домашняя кухня, жизнь в юрте с кочевой семьёй.");
        guide("Бакыт Эсенов", "bakyt@konok.kg", NARYN, "horses,eagle_hunting,jeep", "ru,en", 140, 4.7, 9,
                "+996 700 100 104",
                "Премиальные джип- и конные туры до Чатыр-Куля, встреча с беркутчи, всё снаряжение включено.");

        // Иссык-Куль: 4 гида
        guide("Эрлан Жумабаев", "erlan@konok.kg", ISSYK_KUL, "trekking,mountains,lakes", "ru,en", 70, 4.8, 40,
                "+996 700 100 105",
                "Треккинг из Каракола: Алтын-Арашан, перевал Ала-Куль, горячие источники. Опыт горного гида 10 лет.");
        guide("Аида Мамбетова", "aida@konok.kg", ISSYK_KUL, "culture,history,food", "ru,en,fr", 55, 4.5, 18,
                "+996 700 100 106",
                "Петроглифы Чолпон-Аты, музей Пржевальского, дунганская кухня Каракола. Говорит по-французски.");
        guide("Тимур Осмонов", "timur@konok.kg", ISSYK_KUL, "horses,eagle_hunting,photo", "ru,en,ky", 95, 4.9, 27,
                "+996 700 100 107",
                "Южный берег: каньон Сказка, охота с беркутом в Боконбаеве, конные прогулки вдоль озера.");
        guide("Динара Касымова", "dinara@konok.kg", ISSYK_KUL, "ski,mountains,trekking", "ru,en,de", 120, 4.7, 12,
                "+996 700 100 108",
                "Зимой лыжи и фрирайд на базе Каракол, летом высокогорные маршруты. Сертифицированный инструктор.");

        // Чуй: 2 гида
        guide("Марат Исаев", "marat@konok.kg", CHUY, "trekking,mountains", "ru,en", 45, 4.6, 35,
                "+996 700 100 109",
                "Однодневные походы в Ала-Арчу и Кегети из Бишкека. Идеально для первого знакомства с горами.");
        guide("Салтанат Бекова", "saltanat@konok.kg", CHUY, "culture,history,food", "ru,en,tr", 40, 4.4, 21,
                "+996 700 100 110",
                "Бишкек и окрестности: башня Бурана, Ошский базар, советская архитектура, гастротуры.");

        // Ош: 2 гида
        guide("Улан Ташиев", "ulan@konok.kg", OSH, "history,culture,food", "ru,en,ky", 50, 4.7, 19,
                "+996 700 100 111",
                "Сулайман-Тоо, древний базар Оша, минарет Узгена и южная кухня: плов, самса, лагман.");
        guide("Жамиля Орозова", "jamilya@konok.kg", OSH, "mountains,jeep,trekking", "ru,en,zh", 85, 4.8, 15,
                "+996 700 100 112",
                "Алайская долина, базовый лагерь пика Ленина, озеро Тулпар-Куль. Джип-туры по Памирскому тракту.");

        // Джалал-Абад, Талас, Баткен: по одному гиду
        guide("Каныбек Атабеков", "kanybek@konok.kg", JALAL_ABAD, "trekking,lakes,food", "ru,ky", 50, 4.6, 11,
                "+996 700 100 113",
                "Ореховые леса Арсланбоба и озёра Сары-Челека. Ночёвки в гостевых домах у местных семей.");
        guide("Асель Нурбекова", "asel@konok.kg", TALAS, "history,culture,horses", "ru,en", 35, 4.5, 7,
                "+996 700 100 114",
                "Родина эпоса «Манас»: комплекс Манас-Ордо, конные прогулки в Беш-Таше, сказители-манасчы.");
        guide("Руслан Хасанов", "ruslan@konok.kg", BATKEN, "mountains,trekking,photo", "ru,en", 65, 4.7, 6,
                "+996 700 100 115",
                "Цветок айгуль в Айгуль-Таше, скальные стены Каравшина, абрикосовые сады. Маршруты для смелых.");
    }

    private void seedPlaces() {
        // Иссык-Куль (14)
        place("Каньон Сказка", ISSYK_KUL, "canyon", 42.159, 77.363, false,
                "Красные скалы причудливых форм на южном берегу Иссык-Куля, похожие на замки и драконов.");
        place("Ущелье Джеты-Огуз", ISSYK_KUL, "canyon", 42.330, 78.230, false,
                "Красные скалы «Семь быков» и «Разбитое сердце», долина цветов и горные пастбища.");
        place("Алтын-Арашан", ISSYK_KUL, "nature", 42.367, 78.635, false,
                "Горячие источники в ущелье у подножия пика Палатка, популярная точка треккинга из Каракола.");
        place("Озеро Ала-Куль", ISSYK_KUL, "lake", 42.298, 78.535, false,
                "Бирюзовое высокогорное озеро на высоте 3500 м, одна из самых красивых троп Кыргызстана.");
        place("Свято-Троицкий собор в Караколе", ISSYK_KUL, "culture", 42.491, 78.394, false,
                "Деревянный православный собор конца XIX века, построенный без единого гвоздя.");
        place("Дунганская мечеть в Караколе", ISSYK_KUL, "history", 42.494, 78.399, false,
                "Деревянная мечеть в стиле китайской пагоды, построенная дунганскими мастерами в 1910 году.");
        place("Петроглифы Чолпон-Аты", ISSYK_KUL, "history", 42.666, 77.093, false,
                "Музей под открытым небом: рисунки на камнях возрастом до 3000 лет с изображениями козлов и барсов.");
        place("Водопады ущелья Барскоон", ISSYK_KUL, "waterfall", 42.020, 77.600, false,
                "Каскад водопадов «Слёзы барса» и «Чаша Манаса» на южном берегу Иссык-Куля.");
        place("Горнолыжная база Каракол", ISSYK_KUL, "mountain", 42.450, 78.450, false,
                "Лучший горнолыжный курорт страны: еловые леса, трассы до 3000 м, летом пешие маршруты.");
        place("Григорьевское ущелье", ISSYK_KUL, "nature", 42.750, 77.550, false,
                "Широкая зелёная долина Чон-Ак-Суу с озёрами, ельниками и юртами чабанов.");
        place("Семёновское ущелье", ISSYK_KUL, "nature", 42.750, 77.370, false,
                "Тянь-шаньские ели, горная река и конные прогулки в часе езды от Чолпон-Аты.");
        place("Мемориал Пржевальского", ISSYK_KUL, "history", 42.525, 78.330, false,
                "Музей и могила путешественника Николая Пржевальского на берегу Каракольского залива.");
        place("Юрточный лагерь «Бел-Таш» у Боконбаева", ISSYK_KUL, "yurt_camp", 42.120, 76.990, true,
                "Юрты на берегу озера, ужин из национальных блюд и показ охоты с беркутом для гостей.");
        place("Кафе «Дастархан у озера» в Чолпон-Ате", ISSYK_KUL, "food", 42.650, 77.080, true,
                "Бешбармак, лагман и свежая форель с видом на Иссык-Куль.");

        // Нарын (8)
        place("Озеро Сон-Куль", NARYN, "lake", 41.830, 75.130, false,
                "Высокогорное озеро на 3016 м среди летних пастбищ, юрты кочевников и табуны лошадей.");
        place("Караван-сарай Таш-Рабат", NARYN, "history", 40.823, 75.289, false,
                "Каменный караван-сарай XV века на древнем Шёлковом пути в уединённом ущелье.");
        place("Озеро Чатыр-Куль", NARYN, "lake", 40.620, 75.300, false,
                "Огромное высокогорное озеро у границы с Китаем, место гнездования редких птиц.");
        place("Город Нарын", NARYN, "city", 41.430, 76.000, false,
                "Областной центр в узкой долине реки Нарын, отправная точка к Таш-Рабату и Сон-Кулю.");
        place("Озеро Кёль-Суу", NARYN, "lake", 40.880, 76.950, false,
                "Длинное бирюзовое озеро среди отвесных скал, одно из самых труднодоступных в стране.");
        place("Городище Кошой-Коргон", NARYN, "history", 40.983, 75.647, false,
                "Руины средневековой крепости у села Ат-Башы, связанные с легендами эпоса «Манас».");
        place("Ущелье Салкын-Тёр", NARYN, "nature", 41.450, 76.170, false,
                "Национальный парк с ельниками рядом с Нарыном, хорошее место для короткого похода.");
        place("Юрточный лагерь «Ак-Сай» на Сон-Куле", NARYN, "yurt_camp", 41.850, 75.170, true,
                "Тёплые юрты на берегу Сон-Куля, кумыс, конные прогулки и звёздное небо без засветки.");

        // Чуй (8)
        place("Природный парк Ала-Арча", CHUY, "mountain", 42.560, 74.480, false,
                "Горное ущелье в 40 минутах от Бишкека: ледник Ак-Сай, водопад и тропы любой сложности.");
        place("Башня Бурана", CHUY, "history", 42.746, 75.250, false,
                "Минарет XI века на месте древнего города Баласагун и поле каменных балбалов.");
        place("Площадь Ала-Тоо", CHUY, "city", 42.876, 74.604, false,
                "Главная площадь Бишкека со статуей Манаса, Исторический музей и смена почётного караула.");
        place("Ошский базар в Бишкеке", CHUY, "food", 42.874, 74.571, false,
                "Самый колоритный рынок столицы: специи, сухофрукты, курут и уличная еда.");
        place("Водопад Кегети", CHUY, "waterfall", 42.660, 75.930, false,
                "25-метровый водопад в Кегетинском ущелье, зимой превращается в ледяную колонну.");
        place("Каньоны Конорчек", CHUY, "canyon", 42.580, 75.680, false,
                "Красные марсианские каньоны в Боомском ущелье, почти неизвестные туристам.");
        place("Национальный парк Чон-Кемин", CHUY, "nature", 42.770, 76.240, false,
                "Широкая зелёная долина с рафтингом, конными тропами и гостевыми домами.");
        place("Этно-лагерь «Кок-Жайык» в Чон-Кемине", CHUY, "yurt_camp", 42.780, 76.200, true,
                "Юрточный лагерь у реки: национальные игры, приготовление боорсоков и баня.");

        // Ош (6)
        place("Гора Сулайман-Тоо", OSH, "history", 40.530, 72.787, false,
                "Священная гора в центре Оша, объект Всемирного наследия ЮНЕСКО, музей в пещере.");
        place("Базар Жайма в Оше", OSH, "food", 40.530, 72.800, false,
                "Один из древнейших базаров Центральной Азии на месте торговли Шёлкового пути.");
        place("Базовый лагерь пика Ленина (Ачик-Таш)", OSH, "mountain", 39.550, 72.870, false,
                "Альпийский луг на 3600 м с видом на семитысячник, старт восхождений и треккингов.");
        place("Озеро Тулпар-Куль", OSH, "lake", 39.570, 72.880, false,
                "Небольшое озеро в Алайской долине, в котором отражается пик Ленина.");
        place("Минарет и мавзолеи Узгена", OSH, "history", 40.770, 73.300, false,
                "Караханидский архитектурный комплекс XI–XII веков с резной терракотой.");
        place("Юрточный лагерь «Сары-Могол»", OSH, "yurt_camp", 39.680, 72.890, true,
                "Юрты в Алайской долине с видом на Памир, ужин у очага и трансфер к пику Ленина.");

        // Джалал-Абад (6)
        place("Ореховый лес Арсланбоб", JALAL_ABAD, "nature", 41.340, 72.940, false,
                "Крупнейший в мире естественный орехово-плодовый лес, тропы к водопадам и пасекам.");
        place("Водопады Арсланбоба", JALAL_ABAD, "waterfall", 41.360, 72.960, false,
                "Большой (80 м) и Малый водопады над посёлком, к ним ведут тропы через лес.");
        place("Озеро Сары-Челек", JALAL_ABAD, "lake", 41.870, 71.960, false,
                "Заповедное горное озеро в окружении ельников, часть биосферного резервата ЮНЕСКО.");
        place("Токтогульское водохранилище", JALAL_ABAD, "lake", 41.800, 72.900, false,
                "Огромное рукотворное озеро среди гор на трассе Бишкек — Ош, остановка в пути.");
        place("Мавзолей Шах-Фазиль", JALAL_ABAD, "history", 41.450, 71.800, false,
                "Мавзолей XI–XII веков с уникальным резным орнаментом в селе Сафид-Булан.");
        place("Гостевой дом «Жаңгак» в Арсланбобе", JALAL_ABAD, "food", 41.335, 72.930, true,
                "Домашняя кухня, ореховое варенье и свежий мёд, комнаты с видом на ореховый лес.");

        // Талас (4)
        place("Комплекс Манас-Ордо", TALAS, "history", 42.530, 72.470, false,
                "Мемориал героя эпоса «Манас» с мавзолеем Манас-Кюмбёз XIV века и музеем.");
        place("Национальный парк Беш-Таш", TALAS, "nature", 42.350, 72.480, false,
                "Ущелье с горным озером, арчовыми лесами и конными тропами.");
        place("Перевал Отмок", TALAS, "mountain", 42.270, 73.220, false,
                "Высокогорный перевал 3330 м с панорамой Таласского хребта.");
        place("Город Талас", TALAS, "city", 42.520, 72.240, false,
                "Тихий областной центр, удобная база для поездок к Манас-Ордо и Беш-Ташу.");

        // Баткен (4)
        place("Урочище Айгуль-Таш", BATKEN, "nature", 39.970, 70.860, false,
                "Единственное место в мире, где растёт цветок айгуль, весной здесь проходит фестиваль.");
        place("Ущелье Каравшин", BATKEN, "mountain", 39.680, 70.120, false,
                "Гранитные стены высотой до километра, мекка скалолазов, «кыргызская Патагония».");
        place("Пещера Кан-и-Гут", BATKEN, "nature", 39.930, 71.380, false,
                "Древняя пещера с легендами о сокровищах и подземными галереями.");
        place("Абрикосовые сады Баткена", BATKEN, "food", 40.050, 70.800, false,
                "Знаменитые баткенские абрикосы и сухофрукты, весной долина в цвету.");
    }

    private void guide(String name, String email, Region region, String specialties, String languages,
                       int pricePerDay, double rating, int reviewsCount, String phone, String description) {
        User user = userRepository.save(new User(name, email, Role.GUIDE));
        GuideProfile profile = new GuideProfile();
        profile.setUser(user);
        profile.setRegion(region);
        profile.setSpecialties(specialties);
        profile.setLanguages(languages);
        profile.setPricePerDay(pricePerDay);
        profile.setRating(rating);
        profile.setReviewsCount(reviewsCount);
        profile.setPhone(phone);
        profile.setDescription(description);
        guideRepository.save(profile);
    }

    private void place(String name, Region region, String type, double lat, double lng,
                       boolean promoted, String description) {
        Place place = new Place();
        place.setName(name);
        place.setRegion(region);
        place.setType(type);
        place.setLat(lat);
        place.setLng(lng);
        place.setPromoted(promoted);
        place.setDescription(description);
        placeRepository.save(place);
    }
}
