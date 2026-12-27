package vn.graphplatform.auth.web;

import static vn.graphplatform.web.api.AuditTarget.about;

import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.graphplatform.auth.api.Allow;
import vn.graphplatform.auth.application.AddressService;
import vn.graphplatform.web.api.ApiPaths;
import vn.graphplatform.web.api.Audit;

/** Quản trị hệ thống quản lý các địa chỉ mạng được phép vào. */
@RestController
@RequestMapping(ApiPaths.ROOT + "/auth/addresses")
class AddressController {
    private final AddressService addresses;

    AddressController(AddressService addresses) {
        this.addresses = addresses;
    }

    record Form(String address, String note) {}

    @Allow.SuperAdmin
    @GetMapping
    Object list() {
        return Map.of("addresses", addresses.list(), "current", AddressService.current());
    }

    @Audit("Thêm địa chỉ mạng được phép")
    @Allow.SuperAdmin
    @PostMapping
    Object add(@RequestBody Form form) {
        about(form.address());
        return addresses.add(form.address(), form.note());
    }

    @Audit("Bỏ địa chỉ mạng được phép")
    @Allow.SuperAdmin
    @DeleteMapping("/{id}")
    void remove(@PathVariable long id) {
        addresses.list().stream().filter(item -> item.id() == id).findFirst().ifPresent(item -> about(item.address()));
        addresses.remove(id);
    }
}
