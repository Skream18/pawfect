package hk.pawfect.config;

import hk.pawfect.account.Account;
import hk.pawfect.account.AccountRepository;
import hk.pawfect.shared.Role;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** The people in the README, so password reset can be tried without a registration API. */
@Component
public class DemoAccounts implements ApplicationRunner {

    public static final String PASSWORD = "pawfect-demo";

    private final AccountRepository accounts;
    private final PasswordEncoder passwords;

    public DemoAccounts(AccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    @Override
    public void run(ApplicationArguments args) {
        String hash = null;
        for (Person person : PEOPLE) {
            String email = person.id + "@demo.pawfect.hk";
            if (accounts.findByEmail(email).isPresent()) continue;
            if (hash == null) hash = passwords.encode(PASSWORD);
            accounts.save(Account.activated(person.id, email, person.name, person.role, hash));
        }
    }

    private record Person(String id, String name, Role role) {
    }

    private static final Person[] PEOPLE = {
            new Person("mei", "Mei Lam", Role.OWNER),
            new Person("kit", "Kit Wong", Role.OWNER),
            new Person("ada", "Ada Cheung", Role.OWNER),
            new Person("ivy", "Ivy Tsang", Role.SITTER),
            new Person("tom", "Tom Fung", Role.SITTER),
            new Person("joe", "Joe Lau", Role.SITTER),
            new Person("lena", "Lena Kwok", Role.SITTER),
            new Person("ravi", "Ravi Menon", Role.SITTER),
            new Person("wing", "Wing Chan", Role.SITTER),
            new Person("daniel", "Daniel Ho", Role.SITTER),
            new Person("sam", "Sam Yip", Role.ADMIN)
    };
}
