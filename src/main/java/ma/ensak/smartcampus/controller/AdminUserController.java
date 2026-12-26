package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.AdminUserResponse;
import ma.ensak.smartcampus.dto.ChangeAccountStatusRequest;
import ma.ensak.smartcampus.dto.ChangeRoleRequest;
import ma.ensak.smartcampus.dto.CurrentUserResponse;
import ma.ensak.smartcampus.service.AdminUserService;
import ma.ensak.smartcampus.service.UserRoleService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserRoleService userRoleService;
    private final AdminUserService adminUserService;

    public AdminUserController(UserRoleService userRoleService, AdminUserService adminUserService) {
        this.userRoleService = userRoleService;
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public List<AdminUserResponse> list() {
        return adminUserService.list();
    }

    @PatchMapping("/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlock(@PathVariable Long id,
                       @AuthenticationPrincipal UserDetails admin) {
        adminUserService.unlock(id, admin.getUsername());
    }

    @PatchMapping("/{id}/status")
    public AdminUserResponse changeStatus(@PathVariable Long id,
                                          @Valid @RequestBody ChangeAccountStatusRequest request,
                                          @AuthenticationPrincipal UserDetails admin) {
        return adminUserService.changeStatus(id, request.active(), admin.getUsername());
    }

    /** SC-32 : attribuer un rôle (STUDENT, TEACHER ou ADMIN) à un utilisateur. */
    @PatchMapping("/{id}/role")
    public CurrentUserResponse changeRole(@PathVariable Long id,
                                          @Valid @RequestBody ChangeRoleRequest request,
                                          @AuthenticationPrincipal UserDetails admin) {
        return userRoleService.changeRole(id, request.role(), admin.getUsername());
    }
}
