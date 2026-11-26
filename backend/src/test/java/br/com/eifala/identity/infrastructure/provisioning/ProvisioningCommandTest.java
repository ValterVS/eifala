package br.com.eifala.identity.infrastructure.provisioning;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.eifala.identity.application.AccountProvisioning;
import br.com.eifala.identity.application.AccountProvisioning.AccountAlreadyExistsException;
import br.com.eifala.identity.application.AccountProvisioning.ProvisionedAccount;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The command's handling of input, without Spring or a database (the provisioning itself is faked). */
class ProvisioningCommandTest {

    private static final String PASSWORD = "uma senha bem longa";

    private final List<String> received = new ArrayList<>();
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final List<Integer> exitCodes = new ArrayList<>();
    private boolean emailTaken;

    private final AccountProvisioning fakeProvisioning = new AccountProvisioning(null, null, null, null, null, null) {
        @Override
        public ProvisionedAccount provisionOwner(String email, String displayName, String workspaceName,
                String password) {
            if (emailTaken) {
                throw new AccountAlreadyExistsException();
            }
            received.add(password);
            return new ProvisionedAccount(UUID.randomUUID(), UUID.randomUUID());
        }
    };

    @Test
    void readsThePasswordTwiceWithoutEchoAndNeverPrintsIt() {
        ProvisioningCommand command = command("ana@exemplo.com", "", PASSWORD, PASSWORD);

        command.run(null);

        assertThat(exitCodes).containsExactly(0);
        assertThat(received).containsExactly(PASSWORD);
        assertThat(printed()).contains("Conta criada", "OWNER").doesNotContain(PASSWORD);
    }

    @Test
    void refusesWhenTheConfirmationDiffers() {
        ProvisioningCommand command = command("ana@exemplo.com", "", PASSWORD, "outra senha longa");

        assertThat(command.provision()).isEqualTo(1);
        assertThat(received).isEmpty();
        assertThat(printed()).doesNotContain(PASSWORD, "outra senha");
    }

    @Test
    void requiresAConsoleOrAPasswordFile() {
        ProvisioningCommand command = command("ana@exemplo.com", "");

        assertThat(command.provision()).isEqualTo(1);
        assertThat(printed()).contains("password-file");
    }

    @Test
    void readsThePasswordFromATemporaryFileWhenThereIsNoConsole(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("senha.txt");
        Files.writeString(file, PASSWORD + System.lineSeparator(), StandardCharsets.UTF_8);
        ProvisioningCommand command = command("ana@exemplo.com", file.toString());

        assertThat(command.provision()).isZero();
        assertThat(received).containsExactly(PASSWORD);
    }

    @Test
    void anExistingAccountIsReportedAndNothingIsChanged() {
        emailTaken = true;
        ProvisioningCommand command = command("ana@exemplo.com", "", PASSWORD, PASSWORD);

        assertThat(command.provision()).isEqualTo(1);
        assertThat(printed()).contains("Nada foi alterado");
    }

    @Test
    void requiresEveryNonSecretParameter() {
        ProvisioningCommand command = command("", "", PASSWORD, PASSWORD);

        assertThat(command.provision()).isEqualTo(2);
        assertThat(received).isEmpty();
    }

    private ProvisioningCommand command(String email, String passwordFile, String... typed) {
        Deque<String> answers = new ArrayDeque<>(List.of(typed));
        ProvisioningCommand command = new ProvisioningCommand(fakeProvisioning, null,
                prompt -> answers.isEmpty() ? null : answers.removeFirst().toCharArray(),
                new PrintStream(output, true, StandardCharsets.UTF_8), exitCodes::add);
        command.configure(email, "Ana", "Empresa", passwordFile);
        return command;
    }

    private String printed() {
        return output.toString(StandardCharsets.UTF_8);
    }
}
