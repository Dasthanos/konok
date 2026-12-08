package konok.kg.konok.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import konok.kg.konok.dto.LoginRequest;
import konok.kg.konok.dto.UserDto;
import konok.kg.konok.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Вход")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Вход по email",
            description = "Знакомый email возвращает пользователя, новый создаёт туриста. "
                    + "Демо: tourist@konok.kg (турист), guide@konok.kg (гид).")
    @PostMapping("/login")
    public UserDto login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
