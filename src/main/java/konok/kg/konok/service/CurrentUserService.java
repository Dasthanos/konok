package konok.kg.konok.service;

import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.exception.ApiException;
import konok.kg.konok.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;

/**
 * «Кто делает запрос». Упрощённая авторизация для MVP (без Spring Security):
 * клиент после входа передаёт id пользователя в заголовке X-User-Id.
 *
 * Нет заголовка — 401 (это ловит GlobalExceptionHandler).
 * Нет такого пользователя — 401, роль не подходит — 403.
 */
@Service
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserRepository userRepository;

    /**
     * @param userId  значение заголовка X-User-Id
     * @param allowed какие роли пускаем, например Role.TOURIST
     */
    public User require(Long userId, Role... allowed) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.unauthorized("Пользователь не найден, войдите заново"));

        if (!Arrays.asList(allowed).contains(user.getRole())) {
            throw ApiException.forbidden(allowed.length == 1 && allowed[0] == Role.GUIDE
                    ? "Доступно только гидам"
                    : "Доступно только туристам");
        }
        return user;
    }
}
