package br.com.eifala.identity.infrastructure.provisioning;

import br.com.eifala.identity.application.AccountProvisioning;
import br.com.eifala.identity.application.AccountProvisioning.AccountAlreadyExistsException;
import br.com.eifala.identity.application.AccountProvisioning.ProvisionedAccount;
import java.io.Console;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Local administrative command that provisions the first user, workspace and OWNER membership. It runs
 * only when the {@code provision} profile is explicitly activated (never on a normal start), has no
 * HTTP endpoint, and exits when done. See docs/authentication.md ("Provisionamento inicial").
 *
 * <p>The password is never accepted as a command-line argument. It is read without echo from the
 * console (typed twice), or, when no console is available, from a temporary file named by
 * {@code --eifala.provision.password-file}, which the operator deletes afterwards. Neither the password
 * nor its hash is ever printed or logged.
 */
@Component
@Profile("provision")
class ProvisioningCommand implements ApplicationRunner {

    /** Reads a secret without echoing it. */
    interface SecretReader {
        char[] read(String prompt);
    }

    private final AccountProvisioning provisioning;
    private final ConfigurableApplicationContext context;
    private final SecretReader secretReader;
    private final PrintStream out;
    private final IntConsumer exit;

    @Autowired
    ProvisioningCommand(AccountProvisioning provisioning, ConfigurableApplicationContext context) {
        this(provisioning, context, ProvisioningCommand::readFromConsole, System.out,
                code -> System.exit(SpringApplication.exit(context, () -> code)));
    }

    ProvisioningCommand(AccountProvisioning provisioning, ConfigurableApplicationContext context,
            SecretReader secretReader, PrintStream out, IntConsumer exit) {
        this.provisioning = provisioning;
        this.context = context;
        this.secretReader = secretReader;
        this.out = out;
        this.exit = exit;
    }

    @Value("${eifala.provision.email:}")
    private String email;

    @Value("${eifala.provision.display-name:}")
    private String displayName;

    @Value("${eifala.provision.workspace-name:}")
    private String workspaceName;

    @Value("${eifala.provision.password-file:}")
    private String passwordFile;

    void configure(String email, String displayName, String workspaceName, String passwordFile) {
        this.email = email;
        this.displayName = displayName;
        this.workspaceName = workspaceName;
        this.passwordFile = passwordFile;
    }

    @Override
    public void run(ApplicationArguments args) {
        exit.accept(provision());
    }

    int provision() {
        if (email.isBlank() || displayName.isBlank() || workspaceName.isBlank()) {
            out.println("Informe --eifala.provision.email, --eifala.provision.display-name e"
                    + " --eifala.provision.workspace-name. A senha nunca é passada na linha de comando.");
            return 2;
        }
        char[] password = null;
        try {
            password = readPassword();
            ProvisionedAccount account = provisioning.provisionOwner(email, displayName, workspaceName,
                    new String(password));
            out.println("Conta criada. Usuário: " + account.userId() + " | Empresa: " + account.workspaceId()
                    + " | Papel: OWNER");
            return 0;
        } catch (AccountAlreadyExistsException exists) {
            out.println("Já existe um usuário com este e-mail. Nada foi alterado.");
            return 1;
        } catch (IllegalArgumentException | IllegalStateException invalid) {
            out.println("Provisionamento recusado: " + invalid.getMessage() + ". Nada foi alterado.");
            return 1;
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }

    private char[] readPassword() {
        if (!passwordFile.isBlank()) {
            return readPasswordFile(Path.of(passwordFile));
        }
        char[] first = secretReader.read("Senha (mínimo 12 caracteres): ");
        char[] second = secretReader.read("Confirme a senha: ");
        if (first == null || second == null) {
            throw new IllegalStateException("no console available; use --eifala.provision.password-file");
        }
        try {
            if (!Arrays.equals(first, second)) {
                throw new IllegalArgumentException("the passwords do not match");
            }
            return first;
        } finally {
            Arrays.fill(second, '\0');
        }
    }

    private static char[] readPasswordFile(Path file) {
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.isEmpty()) {
                throw new IllegalArgumentException("the password file is empty");
            }
            return lines.getFirst().toCharArray();
        } catch (IOException e) {
            throw new IllegalStateException("the password file could not be read");
        }
    }

    private static char[] readFromConsole(String prompt) {
        Console console = System.console();
        return console == null ? null : console.readPassword(prompt);
    }
}
