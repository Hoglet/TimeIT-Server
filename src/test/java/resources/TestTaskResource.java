package resources;

import io.dropwizard.testing.junit5.ResourceExtension;
import io.dropwizard.views.common.ViewMessageBodyWriter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.TypedQuery;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.core.HttpHeaders;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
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
import se.solit.timeit.resources.TaskResource;

import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ImmutableList;
import jakarta.ws.rs.client.Client;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.WebTarget;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;
import jakarta.ws.rs.core.Form;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestTaskResource
{
	private static final UUID                taskID          = UUID.randomUUID();
	private static EntityManagerFactory      emf             = Persistence.createEntityManagerFactory("test");
	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));
	private static TaskDAO                   taskDAO;
	private static User                      user;
	private Task                             task;
	private final static HttpSession         mockSession     = Mockito.mock(HttpSession.class);


	public static final ResourceExtension     resources = ResourceExtension.builder()
	                                                                     .addResource( new TaskResource(emf))
	                                                                     .addProvider( new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder())
	                                                                     .addProvider(new TestHttpServletRequestBinder())
	                                                                     .addProvider( new ViewMessageBodyWriter(
	                                                                                         new MetricRegistry(), ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
	                                                                     .addProvider(
	                                                                                  new ContextInjectableProvider<HttpHeaders>(
	                                                                                         HttpHeaders.class, null))
	                                                                     .addProvider(myAuthenticator).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	@BeforeAll
	public static void beforeClass()
	{
		UserDAO userDAO = new UserDAO(emf);
		taskDAO = new TaskDAO(emf);
		user = new User("admin", "Bob B", "password", "email", null);
		User testUser = new User("tester", "Bob B", "password", "email", null);
		userDAO.add(user);
		userDAO.add(testUser);
	}

	@AfterAll
	public static void afterClass()
	{
		emf.close();
	}

	@BeforeEach
	public void setUp()
	{
		task = new Task(taskID, "admin stuff", null, Instant.now().minusSeconds(2), false, user);
		taskDAO.add(task);
	}

	@AfterEach
	public void tearDown()
	{
		EntityManager em = emf.createEntityManager();
		deleteTasks(em);
		deleteTasks(em);
	}

	private void deleteTasks(EntityManager em)
	{
		em.getTransaction().begin();
		TypedQuery<Task> getQuery = em.createQuery("SELECT t FROM Task t", Task.class);
		List<Task> tasks = getQuery.getResultList();
		for (Task task : tasks)
		{
			em.remove(task);
		}
		em.getTransaction().commit();
	}

	@Test
	public final void testAddPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("admin stuff"));
		Assertions.assertTrue(actual.contains("<h2>Add task</h2>"));
		Assertions.assertTrue(actual.contains("<form method=\"POST\" action='/task/add'"));
	}

	@Test
	public final void testEditPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit/" + taskID).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assertions.assertTrue(actual.contains("admin stuff"));
		Assertions.assertTrue(actual.contains("<h2>Edit task</h2>"));
		Assertions.assertTrue(actual.contains("<form method=\"POST\" action='/task/edit'"));
	}

	@Test
	public final void testEditPage_otherUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit/" + taskID).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("tester", "password"));
		try
		{
			resource.request("text/html").get(String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertTrue(e instanceof jakarta.ws.rs.WebApplicationException);
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testAddPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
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
	public final void testAddPostPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		UUID id = UUID.randomUUID();
		String name = "Banarne";
		Task expected = new Task(id, name, null, user);
		Form form = new Form();
		form.param("taskid", id.toString());
		form.param("parent", "");
		form.param("name", name);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Task actual = taskDAO.getByID(id);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getName(), actual.getName());
		Assertions.assertEquals(expected.getParent(), actual.getParent());
	}

	@Test
	public final void testAddPostPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));

		String name = "Banarne";
		Form form = new Form();
		form.param("taskid", taskID.toString());
		form.param("parent", "");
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

	@Test
	public final void testAddPostPage2()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		UUID id = UUID.randomUUID();
		String name = "Banarne";
		Task expected = new Task(id, name, task, user);
		Form form = new Form();
		form.param("taskid", id.toString());
		form.param("parent", task.getID().toString());
		form.param("name", name);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Task actual = taskDAO.getByID(id);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getName(), actual.getName());
		Assertions.assertEquals(expected.getParent(), actual.getParent());
	}

	@Test
	public final void testPostEditPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		String name = "Banarne";
		Task expected = new Task(taskID, name, null, user);
		Form form = new Form();
		form.param("taskid", taskID.toString());
		form.param("parent", "");
		form.param("name", name);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Task actual = taskDAO.getByID(taskID);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getName(), actual.getName());
		Assertions.assertEquals(expected.getParent(), actual.getParent());
	}

	@Test
	public final void testPostEditPage2()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		UUID parentID = UUID.randomUUID();
		Task parent = new Task(parentID, "Parent", null, Instant.now().minusSeconds(3), false, user);
		taskDAO.add(parent);
		UUID id = taskID;
		String name = "Banarne";
		Task expected = new Task(id, name, parent, user);
		Form form = new Form();
		form.param("taskid", id.toString());
		form.param("parent", parent.getID().toString());
		form.param("name", name);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		Task actual = taskDAO.getByID(id);
		Assertions.assertEquals(expected.getID(), actual.getID());
		Assertions.assertEquals(expected.getName(), actual.getName());
		Assertions.assertEquals(expected.getParent().toString(), actual.getParent().toString());
	}

	@Test
	public final void testPostEditPageAuth()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pissword"));

		String id = UUID.randomUUID().toString();
		String name = "Banarne";
		Form form = new Form();
		form.param("taskid", id.toString());
		form.param("parent", "");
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

	@Test
	public final void testPostEditPage_otherUser()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/edit").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("tester", "password"));

		String id = UUID.randomUUID().toString();
		String name = "Banarne";
		Task task = new Task(UUID.fromString(id), name, null, user);
		Form form = new Form();
		form.param("taskid", id.toString());
		form.param("parent", "");
		form.param("name", "Trazan");
		taskDAO.add(task);
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(303, ((jakarta.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
		Task result = taskDAO.getByID(id);
		Assertions.assertEquals(name, result.getName());
	}

	@Test
	public final void testDelete()
	{
		UUID id = UUID.randomUUID();
		Task task2delete = new Task(id, "name", null, user);
		taskDAO.add(task2delete);
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/delete/" + id.toString()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		try
		{
			resource.request("text/html").get(String.class);
		}
		catch (Exception e)
		{
			Assertions.assertTrue(e instanceof jakarta.ws.rs.WebApplicationException);
		}
		Assertions.assertEquals(id, taskDAO.getByID(id).getID());
	}

	@Test
	public final void testDelete_auth()
	{
		UUID id = UUID.randomUUID();
		Task task2delete = new Task(id, "name", null, user);
		taskDAO.add(task2delete);
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/delete/" + id.toString()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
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
		Assertions.assertEquals(task2delete, taskDAO.getByID(id));
	}

	@Test
	public final void testDelete_otherUser()
	{
		UUID id = UUID.randomUUID();
		Task task2delete = new Task(id, "name", null, user);
		taskDAO.add(task2delete);
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/task/delete/" + id.toString()).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("tester", "password"));

		try
		{
			resource.request("text/html").get(String.class);
		}
		catch (Exception e)
		{
			Assertions.assertTrue(e instanceof jakarta.ws.rs.WebApplicationException);
		}
		Assertions.assertEquals(id, taskDAO.getByID(id).getID());
	}

}
