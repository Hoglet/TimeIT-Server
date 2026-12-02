package resources;

import io.dropwizard.testing.junit5.ResourceExtension;
import io.dropwizard.views.common.ViewMessageBodyWriter;

import java.util.UUID;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.HttpHeaders;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import org.mockito.Mockito;

import se.solit.timeit.application.MyAuthenticator;
import se.solit.timeit.dao.TaskDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.IndexResource;

import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ImmutableList;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.WebTarget;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestIndexResource
{
	private static EntityManagerFactory     emf             = Persistence.createEntityManagerFactory("test");
	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));
	private final static HttpSession        mockSession	= Mockito.mock(HttpSession.class);


	public static final ResourceExtension  resources = ResourceExtension.builder()
	                                                                  .addResource(new IndexResource(emf))
	                                                                  .addProvider(new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder())
	                                                                  .addProvider(new TestHttpServletRequestBinder())
	                                                                  .addProvider(new ViewMessageBodyWriter(
	                                                                               new MetricRegistry(), ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
	                                                                  .addProvider(new ContextInjectableProvider<HttpHeaders>(
	                                                                               HttpHeaders.class, null))
	                                                                  .addProvider(myAuthenticator).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	
	
	
	@BeforeAll
	public static void beforeClass()
	{
		UserDAO userDAO = new UserDAO(emf);
		TaskDAO taskDAO = new TaskDAO(emf);
		User user = new User("admin", "Bob B", "password", "email", null);
		userDAO.add(user);
		Task task = new Task(UUID.randomUUID(), "admin stuff", null, user);
		taskDAO.add(task);
	}

	@AfterAll
	public static void afterClass()
	{
		UserDAO userDAO = new UserDAO(emf);
		User user = new User("admin", "Bob B", "password", "email", null);
		userDAO.delete(user);
		emf.close();
	}

	@Test
	public final void testIndexPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("admin stuff"));
	}

	@Test
	public final void testLandingPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<H1>TimeIT server</H1>"));
	}

	@Test
	public final void testLoginPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/login").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		try
		{
			resource.request("text/html").get(String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertTrue(e instanceof jakarta.ws.rs.WebApplicationException);
		}
	}

}
