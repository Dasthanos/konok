package konok.kg.konok.service;

import konok.kg.konok.dto.GuideDto;
import konok.kg.konok.dto.UpdateGuideRequest;
import konok.kg.konok.entity.GuideProfile;
import konok.kg.konok.entity.Region;
import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.exception.ApiException;
import konok.kg.konok.repository.GuideProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Гиды: публичный список и карточка (без телефона)
 * и кабинет гида /api/guides/me (с телефоном, только для самого гида).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GuideService {

    private static final List<String> LANGUAGES = List.of("ru", "en", "ky", "de", "fr", "zh", "tr");

    private final GuideProfileRepository guideRepository;
    private final CurrentUserService currentUser;

    /** region == null: все гиды. Сортировка по рейтингу, лучшие сверху. */
    public List<GuideDto> list(Region region) {
        var guides = (region == null)
                ? guideRepository.findAllByOrderByRatingDescIdAsc()
                : guideRepository.findByRegionOrderByRatingDescIdAsc(region);
        return guides.stream().map(GuideDto::from).toList();
    }

    public GuideDto get(Long id) {
        return guideRepository.findById(id)
                .map(GuideDto::from)
                .orElseThrow(() -> ApiException.notFound("Гид не найден"));
    }

    /** Кабинет: свой профиль вместе с телефоном. */
    public GuideDto me(Long userId) {
        return GuideDto.from(requireOwnProfile(userId), true);
    }

    /** Гид меняет свой профиль. Рейтинг и число отзывов не меняются: их считает система. */
    @Transactional
    public GuideDto updateMe(Long userId, UpdateGuideRequest request) {
        GuideProfile profile = requireOwnProfile(userId);

        List<String> specialties = checkCodes(request.specialties(), Interests.LABELS.keySet(), "Неизвестная специализация");
        List<String> languages = checkCodes(request.languages(), LANGUAGES, "Неизвестный язык");

        User user = profile.getUser();
        user.setName(request.name().strip());
        profile.setRegion(request.region());
        profile.setSpecialties(String.join(",", specialties));
        profile.setLanguages(String.join(",", languages));
        profile.setPricePerDay(request.pricePerDay());
        profile.setDescription(blankToNull(request.description()));
        profile.setPhone(blankToNull(request.phone()));
        // save() не нужен: изменения сохранятся сами в конце транзакции

        return GuideDto.from(profile, true);
    }

    private GuideProfile requireOwnProfile(Long userId) {
        User user = currentUser.require(userId, Role.GUIDE);
        return guideRepository.findByUserId(user.getId())
                .orElseThrow(() -> ApiException.notFound("Профиль гида не найден"));
    }

    /** Приводит коды к нижнему регистру, убирает повторы; неизвестный код — 400. */
    private static List<String> checkCodes(List<String> codes, Collection<String> allowed, String error) {
        List<String> result = new ArrayList<>();
        for (String code : codes) {
            String c = code == null ? "" : code.strip().toLowerCase();
            if (!allowed.contains(c)) {
                throw ApiException.badRequest(error + ": «" + code + "». Допустимо: " + String.join(", ", allowed));
            }
            if (!result.contains(c)) {
                result.add(c);
            }
        }
        return result;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
