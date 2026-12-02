package resources;

import io.dropwizard.testing.junit5.ResourceExtension;
import io.dropwizard.views.common.ViewMessageBodyWriter;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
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
import se.solit.timeit.dao.TimeDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.Time;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.TimeResource;

import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ImmutableList;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;
import jakarta.ws.rs.core.Form;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestTimeResource
{
	private static final UUID            timeID = UUID.randomUUID();
	private static final UUID            taskID = UUID.randomUUID();
	private static EntityManagerFactory  emf = Persistence.createEntityManagerFactory("test");
	private static TimeDAO               timeDAO;
	private static User                  user;
	private final static HttpSession     mockSession  = Mockito.mock(HttpSession.class);

	private static Time                  time;
	private static Task                  task;
	private static Instant               now           = Instant.now();
	private static ZoneId                zone          = ZonedDateTime.now().getZone();
	private final  static String         comment       = "Just a comment";
	private final  DateTimeFormatter     dateFormatter = DateTimeFormatter.ofPattern("yyy-MM-dd");
	private final  DateTimeFormatter     timeFormatter = DateTimeFormatter.ofPattern("HH:mm");

	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));


	public static final ResourceExtension    resources  = ResourceExtension.builder()
	                                                                     .addResource(new TimeResource(emf))
	                                                                     .addProvider(
	                                                                           new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder()
	                                                                                  )
	                                                                     .addProvider(new TestHttpServletRequestBinder())
	                                                                     .addProvider(
	                                                                           new ViewMessageBodyWriter(
	                                                                                 new MetricRegistry(), ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
	                                                                     .addProvider(
	                                                                           new ContextInjectableProvider<HttpHeaders>(
	                                                                                 HttpHeaders.class, null))
	                                                                     .addProvider(myAuthenticator).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	@BeforeAll
	public static void beforeClass() throws SQLException
	{
		UserDAO userDAO = new UserDAO(emf);
		timeDAO = new TimeDAO(emf);
		TaskDAO taskDAO = new TaskDAO(emf);
		user = new User("admin", "Bob B", "password", "email", null);
		userDAO.add(user);
		task = new Task(taskID, "Task", null, user);
		taskDAO.add(task);
		
		Instant start = Instant.ofEpochSecond(0);
		Instant stop = Instant.ofEpochSecond(1);
		time = new Time(timeID, start, stop, false, now, task, comment);
		timeDAO.add(time);
	}

	@AfterAll
	public static void afterClass()
	{
		emf.close();
	}

	@Test
	public final void testEditTimePage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/edit/" + timeID.toString()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<h2>Edit time</h2>"));
		Assertions.assertTrue(actual.contains("<form method=\"POST\" action='/time/edit'"));
	}

	@Test
	public final void testEditTimePageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/edit/" + timeID.toString()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));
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
	public final void testEditTimePostPage() throws SQLException
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		Mockito.when(mockSession.getAttribute("returnPoint")).thenReturn("/");
		ZonedDateTime start = now.atZone(zone).withSecond(0);
		ZonedDateTime stop = start.plusSeconds(60);

		Time expected = new Time(timeID, start.toInstant(), stop.toInstant(), false, stop.toInstant(), task, comment);

		Form form = new Form();
		form.param("timeid", timeID.toString());		
		form.param("date", start.format(dateFormatter));
		form.param("start", start.format(timeFormatter));
		form.param("stop", stop.format(timeFormatter));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Time actual = timeDAO.getByID(timeID);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getStart().toString(), actual.getStart().toString());
		Assertions.assertEquals(expected.getStop().toString(), actual.getStop().toString());
		Assertions.assertEquals(expected.getTask().getID(), actual.getTask().getID());
	}

	@Test
	public final void testEditTimePostPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));

		ZonedDateTime start = now.atZone(zone);
		ZonedDateTime stop = start.plusSeconds(60);

		Form form = new Form();
		form.param("timeid", timeID.toString());
		form.param("date", start.format(dateFormatter));
		form.param("start", start.format(timeFormatter));
		form.param("stop", stop.format(timeFormatter));

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testAddPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("<h2>Add time</h2>"));
		Assertions.assertTrue(actual.contains("<form method=\"POST\" action='/time/add'"));
	}

	@Test
	public final void testAddPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));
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
	public final void testAddPostPage() throws SQLException
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		UUID id = UUID.randomUUID();
		ZonedDateTime start = now.atZone(zone).withSecond(0).withNano(0);
		ZonedDateTime stop = start.plusSeconds(60);

		Time expected = new Time(id, start.toInstant(), stop.toInstant(), false, stop.toInstant(), task, comment);

		Form form = new Form();
		form.param("timeid", id.toString());
		form.param("date", start.format(dateFormatter));

		form.param("start", start.format(timeFormatter));
		form.param("stop", stop.format(timeFormatter));
		form.param("taskid", task.getID().toString());

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Time actual = timeDAO.getByID(id);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getStart().toString(), actual.getStart().toString());
		Assertions.assertEquals(expected.getStop().toString(), actual.getStop().toString());
		Assertions.assertEquals(expected.getTask().getID(), actual.getTask().getID());
	}

	@Test
	public final void testAddPostPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/time/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));

		String name = "Banarne";
		Form form = new Form();
		form.param("timeid", timeID.toString());
		form.param("parent", null);
		form.param("name", name);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}
}
