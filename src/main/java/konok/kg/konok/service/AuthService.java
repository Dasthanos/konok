package konok.kg.konok.service;

import konok.kg.konok.dto.LoginRequest;
import konok.kg.konok.dto.UserDto;
import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;
import konok.kg.konok.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Упрощённый вход для MVP: без паролей, только по email.
 * Знакомый email: возвращаем пользователя. Новый email: создаём туриста.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;

    @Transactional
    public UserDto login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> userRepository.save(
                        new User(nameFor(request.name(), email), email, Role.TOURIST)));
        return UserDto.from(user);
    }

    /** Если имя не передали, берём часть email до @: anna@mail.com -> anna. */
    private String nameFor(String name, String email) {
        if (name != null && !name.isBlank()) {
            return name.trim();
        }
        return email.substring(0, email.indexOf('@'));
    }
}
