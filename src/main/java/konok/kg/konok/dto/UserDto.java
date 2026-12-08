package konok.kg.konok.dto;

import konok.kg.konok.entity.Role;
import konok.kg.konok.entity.User;

/** Пользователь в ответе API. Фронт сохраняет id и передаёт его в заголовке X-User-Id. */
public record UserDto(Long id, String name, String email, Role role) {

    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getName(), user.getEmail(), user.getRole());
    }
}
