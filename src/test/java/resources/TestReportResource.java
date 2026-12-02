package resources;

import io.dropwizard.testing.junit5.ResourceExtension;
import io.dropwizard.views.common.ViewMessageBodyWriter;

import java.util.Locale;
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
import se.solit.timeit.resources.ReportResource;

import com.codahale.metrics.MetricRegistry;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.WebTarget;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestReportResource
{
	private static EntityManagerFactory      emf              = Persistence.createEntityManagerFactory("test");

	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));

	private static User                      user;
	private static String                    taskID;
	private static User                      otheruser;

	private final static HttpSession         mockSession      = Mockito.mock(HttpSession.class);

	@SuppressWarnings("deprecation")

	public static final ResourceExtension     resources  = ResourceExtension.builder()
	                                                                      .addResource(new ReportResource(emf))
	                                                                      .addProvider(
	                                                                                 new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder())
	                                                                      .addProvider(new TestHttpServletRequestBinder())
	                                                                      .addProvider(
	                                                                                 new ViewMessageBodyWriter(
	                                                                                 new MetricRegistry(), com.google.common.collect.ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
	                                                                      .addProvider(
	                                                                                 new ContextInjectableProvider<HttpHeaders>(
	                                                                                            HttpHeaders.class, null))
	                                                                      .addProvider(myAuthenticator).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	@BeforeAll
	public static void beforeClass()
	{
		Locale.setDefault(new Locale("en", "UK"));
		UserDAO userDAO = new UserDAO(emf);
		user = new User("admin", "Bob B", "password", "email", null);
		otheruser = new User("minion", "Do er", "password", "email", null);
		userDAO.add(user);
		userDAO.add(otheruser);
		taskID = UUID.randomUUID().toString();
		Task task = new Task(UUID.fromString(taskID), "TaskName", null, user);
		TaskDAO taskDAO = new TaskDAO(emf);
		taskDAO.add(task);
	}

	@AfterAll
	public static void tearDownAfterClass() throws Exception
	{
		emf.close();
	}

	@Test
	public void testDayReport()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12/1").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<div id=\"DayReport\""));
		Assertions.assertTrue(actual.contains("<div id=\"month\">December</div>"));
		Assertions.assertTrue(actual.contains("<div id=\"year\">2014</div>"));
	}

	@Test
	public void testGetDayReport_wrongUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12/1").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		try
		{
			resource.request("text/html").get(String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testGetMonthReport()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<div id=\"MonthReport\""));
		Assertions.assertTrue(actual.contains("<div id=\"month\">December</div>"));
		Assertions.assertTrue(actual.contains("<div id=\"year\">2014</div>"));
	}

	@Test
	public void testGetYearReport()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<div id=\"YearReport\""));
		Assertions.assertTrue(actual.contains("<div id=\"year\">2014</div>"));
	}

	@Test
	public void testGetYearReport_wrongUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		try
		{
			resource.request("text/html").get(String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testGetMonthReport_wrongPassword()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "pissword"));
		try
		{
			resource.request("text/html").get(String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testGetMonthReport_otherUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		try
		{
			resource.request("text/html").get(String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTaskDetailReport()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12/1/" + taskID).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<div id=\"DetailsReport\""));
		Assertions.assertTrue(actual.contains("<div id=\"month\">December</div>"));
		Assertions.assertTrue(actual.contains("<div id=\"year\">2014</div>"));
		Assertions.assertTrue(actual.contains("<h2> TaskName </h2>"));
	}

	@Test
	public void testTaskDetailReport_wrongUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/report/minion/2014/12/1/" + taskID).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		try
		{
			resource.request("text/html").get(String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

}
