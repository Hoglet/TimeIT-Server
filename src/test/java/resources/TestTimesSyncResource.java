package resources;

import io.dropwizard.testing.junit5.ResourceExtension;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.TypedQuery;
import jakarta.ws.rs.core.HttpHeaders;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;

import se.solit.timeit.application.MyAuthenticator;
import se.solit.timeit.dao.TaskDAO;
import se.solit.timeit.dao.TimeDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Role;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.Time;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.TimesSyncResource;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.GenericType;

import org.glassfish.jersey.client.ClientProperties;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestTimesSyncResource
{

	private static final String             TESTMAN_ID = "testman";
	private static EntityManagerFactory     emf        = Persistence.createEntityManagerFactory("test");
	private static UserDAO                  userdao    = new UserDAO(emf);
	private static TaskDAO                  taskdao    = new TaskDAO(emf);
	private static TimeDAO                  timedao    = new TimeDAO(emf);
	private static User                     user;
	private static Task                     task;
	private static GenericType<List<Time>>  returnType = new GenericType<List<Time>>()
															{
															};
	private static Time                     time;

	private static org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));
	private static Instant                  now;
	private        Instant                  start   = Instant.ofEpochSecond(11);
	private        Instant                  stop    = Instant.ofEpochSecond(101);

	private static UUID						timeID  = UUID.randomUUID();
	private final static String             comment = "Just a comment";


	public static final ResourceExtension	resources = ResourceExtension.builder()
	                                                                    .addProvider(
	                                                                            new ContextInjectableProvider<HttpHeaders>(
	                                                                                    HttpHeaders.class, null))
	                                                                    .addProvider(myAuthenticator)
	                                                                    .addResource(new TimesSyncResource(emf)).addProperty(ClientProperties.FOLLOW_REDIRECTS, false).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	private WebTarget                     resource;

	@BeforeAll
	public static void beforeClass()
	{
		now = Instant.ofEpochSecond(100);
		user = new User(TESTMAN_ID, TESTMAN_ID, "password", "", new ArrayList<Role>());
		userdao.add(user);
		task = new Task(UUID.randomUUID(), "Task1", null, now, false, user);
		taskdao.add(task);

		Instant  l_start = Instant.ofEpochSecond(10);
		Instant  l_stop  = Instant.ofEpochSecond(100);

		time = new Time(timeID, l_start, l_stop, false, now, task, comment);
	}

	@AfterAll
	public static void afterClass()
	{
		emf.close();
	}

	@BeforeEach
	public void setUp()
	{
	}

	@AfterEach
	public void tearDown()
	{
		EntityManager em = emf.createEntityManager();
		em.getTransaction().begin();
		TypedQuery<Time> getQuery = em.createQuery("SELECT t FROM Time t", Time.class);
		List<Time> times = getQuery.getResultList();
		for (Time time : times)
		{
			em.remove(time);
		}
		em.getTransaction().commit();
	}

	@Test
	public void testTimesGet() throws SQLException
	{
		timedao.add(time);
		resource = resources.getJerseyTest().target("/sync/times/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		List<Time> resultingTimes = resource.request("application/json").get(returnType);
		Assertions.assertEquals(resultingTimes.size(), 1);
		Time resultingTime = resultingTimes.get(0);
		Assertions.assertTrue(resultingTime.equals(time));
	}

	@Test
	public void testTimesGet_attackOtherUser() throws SQLException
	{
		timedao.add(time);
		resource = resources.getJerseyTest().target("/sync/times/otherman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").get(returnType);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTimesSync()
	{
		List<Time> timesToSend = new ArrayList<Time>();

		Time newTime = new Time(timeID, start, stop, false, now, task, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		List<Time> resultingTimes = resource.request("application/json").put(Entity.json(timesToSend), returnType);
		Assertions.assertEquals(1, resultingTimes.size(), "Number of times returned");
		Time resultingTime = resultingTimes.get(0);
		Assertions.assertTrue(resultingTime.equals(newTime));
	}

	@Test
	public void testTimesSyncRanged()
	{
		List<Time> timesToSend = new ArrayList<Time>();
		Instant  changed = Instant.ofEpochSecond(100);

		Time newTime = new Time(timeID, start, stop, false, changed, task, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/testman/101").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		List<Time> resultingTimes = resource.request("application/json").put(Entity.json(timesToSend), returnType);
		Assertions.assertEquals(0, resultingTimes.size(), "Number of times returned");

		resource = resources.getJerseyTest().target("/sync/times/testman/100").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		resultingTimes = resource.request("application/json").put(Entity.json(timesToSend), returnType);
		Assertions.assertEquals(1, resultingTimes.size(), "Number of times returned");

	}

	@Test
	public void testTimesSyncRanged_attackOtherUser()
	{
		List<Time> timesToSend = new ArrayList<Time>();

		Time newTime = new Time(timeID, start, stop, false, now, task, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/otherman/100").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(timesToSend), returnType);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTimesSync_attackOtherUser()
	{
		List<Time> timesToSend = new ArrayList<Time>();

		Time newTime = new Time(timeID,  start, stop, false, now, task, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/otherman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(timesToSend), returnType);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTimesSync_attackDirtyData()
	{
		List<Time> timesToSend = new ArrayList<Time>();
		User otherUser = new User("innocent", "bystander", "unkown", "", null);
		userdao.add(otherUser);
		Task otherTask = new Task(UUID.randomUUID(), "d", null, now, false, otherUser);
		taskdao.add(otherTask);

		Time newTime = new Time(timeID, start, stop, false, now, otherTask, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(timesToSend), returnType);
			Assertions.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

}
