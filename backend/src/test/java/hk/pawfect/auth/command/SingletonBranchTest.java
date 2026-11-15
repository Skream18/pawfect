package hk.pawfect.auth.command;

import hk.pawfect.auth.otp.OtpService;
import hk.pawfect.auth.provider.AuthenticationProviders;
import hk.pawfect.auth.user.UserAccountService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** The Invoker's bounded history and the two singletons' "not started yet" guard. */
class SingletonBranchTest {

    @Test
    void theHistoryKeepsOnlyTheMostRecentHundredCommands() {
        Invoker invoker = new Invoker();
        for (int i = 0; i < 105; i++) {
            invoker.execute(() -> "ok");
        }

        assertThat(invoker.getHistory()).hasSize(100);
        assertThat(Invoker.getInstance()).isSameAs(invoker);
    }

    @Test
    void theInvokerSingletonRefusesToBeUsedBeforeTheApplicationStarts() throws Exception {
        Invoker running = new Invoker();
        try {
            clear(Invoker.class);
            assertThatThrownBy(Invoker::getInstance).hasMessage("The application has not started yet");
        } finally {
            set(Invoker.class, running);
        }
        assertThat(Invoker.getInstance()).isSameAs(running);
    }

    @Test
    void theUserControllerSingletonRefusesToBeUsedBeforeTheApplicationStarts() throws Exception {
        UserController running = new UserController(mock(UserAccountService.class), mock(OtpService.class),
                new AuthenticationProviders(List.of()));
        try {
            clear(UserController.class);
            assertThatThrownBy(UserController::getInstance).hasMessage("The application has not started yet");
        } finally {
            set(UserController.class, running);
        }
        assertThat(UserController.getInstance()).isSameAs(running);
    }

    private static void clear(Class<?> type) throws Exception {
        set(type, null);
    }

    private static void set(Class<?> type, Object value) throws Exception {
        Field field = type.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, value);
    }
}
