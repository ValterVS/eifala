package br.com.eifala.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.info.BuildProperties;

class ApiInfoControllerTest {

    @Test
    void returnsOfficialProductIdentityAndBuildVersion() {
        Properties properties = new Properties();
        properties.setProperty("version", "1.2.3");
        StaticListableBeanFactory beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("buildProperties", new BuildProperties(properties));
        ObjectProvider<BuildProperties> provider = beanFactory.getBeanProvider(BuildProperties.class);

        var response = new ApiInfoController(provider).info();

        assertThat(response.name()).isEqualTo("Ei, fala!");
        assertThat(response.description()).isEqualTo("Plataforma de atendimento inteligente");
        assertThat(response.version()).isEqualTo("1.2.3");
    }

    @Test
    void fallsBackToUnknownVersionWhenBuildInfoIsMissing() {
        ObjectProvider<BuildProperties> provider = new StaticListableBeanFactory()
                .getBeanProvider(BuildProperties.class);

        var response = new ApiInfoController(provider).info();

        assertThat(response.version()).isEqualTo("unknown");
    }
}
