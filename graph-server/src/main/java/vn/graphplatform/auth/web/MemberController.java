package vn.graphplatform.auth.web;

import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.application.AccountService;
import vn.graphplatform.auth.application.MemberService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Quản trị không gian giao quyền cho người khác. */
@RestController
@RequestMapping(ApiPaths.SPACE + "/auth")
class MemberController {
    private final MemberService members;
    private final AccountService accounts;

    MemberController(MemberService members, AccountService accounts) {
        this.members = members;
        this.accounts = accounts;
    }

    record MemberForm(boolean admin, List<Long> roles) {}

    @Allow.SpaceAdmin
    @GetMapping("/members")
    Object members(@PathVariable String space) {
        return members.members(space);
    }

    /** Tìm tài khoản để thêm vào không gian. */
    @Allow.SpaceAdmin
    @GetMapping("/candidates")
    Object candidates(@PathVariable String space, @RequestParam(defaultValue = "") String query) {
        return accounts.names(query);
    }

    @Audit("Đổi quyền của thành viên")
    @Allow.SpaceAdmin
    @PutMapping("/members/{username}")
    Object save(@PathVariable String space, @PathVariable String username, @RequestBody MemberForm form) {
        return members.save(space, username, form.admin(), form.roles());
    }

    @Audit("Bỏ thành viên khỏi không gian")
    @Allow.SpaceAdmin
    @DeleteMapping("/members/{username}")
    void remove(@PathVariable String space, @PathVariable String username) {
        members.remove(space, username);
    }
}
