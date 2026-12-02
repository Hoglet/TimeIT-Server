package resources;

import static org.junit.Assert.fail;
import io.dropwizard.testing.junit.ResourceTestRule;
import io.dropwizard.views.ViewMessageBodyWriter;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Persistence;
import javax.servlet.http.HttpSession;
import javax.ws.rs.core.HttpHeaders;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.mockito.Mockito;

import se.solit.timeit.application.MyAuthenticator;
import se.solit.timeit.dao.RoleDAO;
import se.solit.timeit.dao.TaskDAO;
import se.solit.timeit.dao.TimeDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Role;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.Time;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.UserResource;

import com.codahale.metrics.MetricRegistry;
import com.google.common.collect.ImmutableList;
import javax.ws.rs.client.Client;
import javax.ws.rs.client.Entity;
import javax.ws.rs.client.WebTarget;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;
import javax.ws.rs.core.Form;

public class TestUserResource
{
	private static EntityManagerFactory     emf             = Persistence.createEntityManagerFactory("test");

	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));

	private static UserDAO                  userDAO;

	private static User                     admin;
	private User                            minion;
	private final static HttpSession        mockSession     = Mockito.mock(HttpSession.class);

	@ClassRule
	public static final ResourceTestRule  resources = ResourceTestRule.builder()
	                                                                  .addResource(new UserResource(emf))
	                                                                  .addProvider(
	                                                                         new io.dropwizard.jersey.sessions.SessionFactoryProvider.Binder())
	                                                                      .addProvider(new TestHttpServletRequestBinder())
	                                                                  .addProvider(
	                                                                         new ViewMessageBodyWriter(
	                                                                         new MetricRegistry(), ImmutableList.of(new se.solit.timeit.views.NoAutoEscapeFreemarkerViewRenderer())))
	                                                                  .addProvider(
	                                                                         new ContextInjectableProvider<HttpHeaders>(
	                                                                              HttpHeaders.class, null))
	                                                                  .addProvider(myAuthenticator).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	private Instant      start   = Instant.ofEpochSecond(0);
	private Instant      stop    = Instant.ofEpochSecond(100);
	private final String comment = "Just a comment";

	@BeforeClass
	public static void beforeClass()
	{
		userDAO = new UserDAO(emf);
		RoleDAO roleDAO = new RoleDAO(emf);
		roleDAO.add(new Role(Role.ADMIN));
		Collection<Role> roles = new ArrayList<Role>();
		roles.add(new Role(Role.ADMIN));
		admin = new User("admin", "Bob B", "password", "email", roles);
		userDAO.add(admin);
	}

	@AfterClass
	public static void afterClass()
	{
		emf.close();
	}

	@Before
	public void setUp()
	{
		minion = new User("minion", "Bob C", "password", "email", null);
		userDAO.add(minion);
	}

	@After
	public void tearDown()
	{
		try
		{
			userDAO.delete(minion);
		}
		catch (EntityNotFoundException e)
		{

		}
	}

	@Test
	public final void testAdmin()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		Mockito.when(mockSession.getAttribute("message")).thenReturn("apa");

		String actual = resource.request("text/html").get(String.class);
		Assert.assertTrue(actual.contains("Bob B"));
	}

	@Test
	public final void testAdmin_failAccess()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		try
		{
			resource.request("text/html").get(String.class);
			fail("Should be denied");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserEditGet_Self()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/minion").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		String actual = resource.request("text/html").get(String.class);

		Assert.assertTrue(actual.contains("Bob C"));
		Assert.assertTrue(actual.contains("action='/user/minion'"));
	}

	@Test
	public final void testUserEditGet_OtherUserWithRights()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/minion").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		String actual = resource.request("text/html").get(String.class);

		Assert.assertTrue(actual.contains("Bob C"));
		Assert.assertTrue(actual.contains("action='/user/minion'"));
	}

	@Test
	public final void testUserEditGet_otherUserWithoutRights()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/admin").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		try
		{
			resource.request("text/html").get(String.class);
			Assert.fail("Should have denied access");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserEdit()
	{
		Client client = resources.client();

		String username = minion.getUsername();
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		User expected = new User(username, name, password, email, roles2);
		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertTrue(expected.equals(actual));
	}

	@Test
	public final void testUserEdit_retainOldPassword()
	{
		Client client = resources.client();

		String username = minion.getUsername();
		String name = "Banarne";
		String password = "Password";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		User expected = new User(username, name, password, email, roles2);
		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", "");
		form.param("email", email);
		form.asMap().put("roles", roles);

		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertEquals(expected.getName(), actual.getName());
		Assert.assertEquals(minion.getPassword(), actual.getPassword());
		Assert.assertEquals(expected.getEmail(), actual.getEmail());
		Assert.assertEquals("Active roles:", 1, actual.getRoles().size());

	}

	@Test
	public final void testUserEdit_personalEditingSave()
	{
		Client client = resources.client();

		String username = minion.getUsername();
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		User expected = new User(username, name, password, email, roles2);

		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertEquals(expected.getName(), actual.getName());
		Assert.assertEquals(expected.getPassword(), actual.getPassword());
		Assert.assertEquals(expected.getEmail(), actual.getEmail());
		Assert.assertEquals("Active roles:", 0, actual.getRoles().size());

	}

	@Test
	public final void testUserEdit_personalEditingSaveOfOtherUser()
	{
		String username = admin.getUsername();
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertEquals(admin, actual);
	}

	@Test
	public final void testUserEdit_notAuthorized()
	{

		String username = minion.getUsername();
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		User expected = new User(username, name, password, email, roles2);
		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertFalse(expected.equals(actual));
	}

	@Test
	public final void testUserAdd()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		String username = "apa";
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		User expected = new User(username, name, password, email, roles2);
		Form form = new Form();
		form.param("submitType", "save");
		form.param("userName", username);
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertTrue(expected.equals(actual));
	}

	@Test
	public final void testUserAdd_withoutRights()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		String username = "apa";
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		Form form = new Form();
		form.param("submitType", "save");
		form.param("userName", username);
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
			Assert.fail("Should have thrown an Exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserDelete() throws SQLException
	{

		String username = "minion";
		User expected = userDAO.getUser(username);
		Assert.assertEquals(minion, expected);

		Task task = new Task(UUID.randomUUID(), "parent", null, Instant.now(), true, minion);
		TaskDAO taskdao = new TaskDAO(emf);
		taskdao.add(task);

		UUID timeID = UUID.randomUUID();
		Time time = new Time(timeID, start, stop, false, Instant.now(), task, comment);
		TimeDAO timedao = new TimeDAO(emf);
		timedao.add(time);

		Form form = new Form();
		List<String> users = new ArrayList<String>();
		users.add(username);
		form.param("submitType", "OK");
		form.asMap().put("userSelector", users);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/delete/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}

		User actual = userDAO.getUser(username);
		Assert.assertTrue(null == actual);
	}

	@Test
	public final void testUserDelete_withoutRights() throws SQLException
	{
		String username = "minion";
		User expected = userDAO.getUser(username);
		Assert.assertEquals(minion, expected);

		Task task = new Task(UUID.randomUUID(), "parent", null, Instant.now(), true, minion);
		TaskDAO taskdao = new TaskDAO(emf);
		taskdao.add(task);

		UUID timeID = UUID.randomUUID();
		Time time = new Time(timeID, start, stop, false, Instant.now(), task, comment);
		TimeDAO timedao = new TimeDAO(emf);
		timedao.add(time);

		Form form = new Form();
		List<String> users = new ArrayList<String>();
		users.add(username);
		form.param("submitType", "OK");
		form.asMap().put("userSelector", users);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/delete/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserAdd_notAuthorized()
	{
		String username = "apa";
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		Form form = new Form();
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(303, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserAdd_wrongCredentials()
	{

		String username = "apa";
		String name = "Banarne";
		String password = "Pasvord";
		String email = "emajl";
		List<String> roles = new ArrayList<String>();
		roles.add(Role.ADMIN);
		Collection<Role> roles2 = new ArrayList<Role>();
		roles2.add(new Role(Role.ADMIN));
		Form form = new Form();
		form.param("submitType", "save");
		form.param("name", name);
		form.param("password", password);
		form.param("email", email);
		form.asMap().put("roles", roles);

		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/" + username).property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "pword"));
		try
		{
			resource.request("text/html").post(Entity.form(form), String.class);
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserEditPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/minion").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));
		String actual = resource.request("text/html").get(String.class);
		Assert.assertTrue(actual.contains("class=\"tab selected\"><h2>Edit</h2>"));
		Assert.assertTrue(actual.contains("<td>minion</td>"));
	}

	@Test
	public final void testUserAddPage()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		String actual = resource.request("text/html").get(String.class);
		Assert.assertTrue(actual.contains("class=\"tab selected\"><h2>Add user</h2>"));
	}

	@Test
	public final void testUserAddPage_withoutRights()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/add").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		try
		{
			resource.request("text/html").get(String.class);
			Assert.fail("Should have thrown an exceptoion");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public final void testUserDeleteConfirm()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/delete/minion").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("admin", "password"));

		String actual = resource.request("text/html").get(String.class);
		Assert.assertTrue(actual.contains("action='/user/delete/minion'"));
	}

	@Test
	public final void testUserDeleteConfirm_withoutRights()
	{
		Client client = resources.client();
		WebTarget resource = resources.getJerseyTest().target("/user/delete/minion").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic("minion", "password"));

		try
		{
			resource.request("text/html").get(String.class);
			Assert.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((javax.ws.rs.WebApplicationException) e).getResponse().getStatus());
		}
	}

}
