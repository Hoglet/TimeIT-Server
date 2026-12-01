package resources;

import io.dropwizard.testing.junit.ResourceTestRule;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Persistence;
import javax.persistence.TypedQuery;
import javax.ws.rs.core.HttpHeaders;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;

import se.solit.timeit.application.MyAuthenticator;
import se.solit.timeit.dao.TaskDAO;
import se.solit.timeit.dao.TimeDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Role;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.Time;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.TimesSyncResource;

import javax.ws.rs.WebApplicationException;
import javax.ws.rs.client.Entity;
import javax.ws.rs.client.WebTarget;
import javax.ws.rs.core.GenericType;

import org.glassfish.jersey.client.ClientProperties;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;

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

	@ClassRule
	public static final ResourceTestRule	resources = ResourceTestRule.builder()
	                                                                    .addProvider(
	                                                                            new ContextInjectableProvider<HttpHeaders>(
	                                                                                    HttpHeaders.class, null))
	                                                                    .addProvider(myAuthenticator)
	                                                                    .addResource(new TimesSyncResource(emf)).addProperty(ClientProperties.FOLLOW_REDIRECTS, false).setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory()).build();

	private WebTarget                     resource;

	@BeforeClass
	public static void beforeClass()
	{
		now = Instant.ofEpochSecond(100);
		user = new User(TESTMAN_ID, TESTMAN_ID, "password", "", new ArrayList<Role>());
		userdao.add(user);
		task = new Task(UUID.randomUUID(), "Task1", null, false, now, false, user);
		taskdao.add(task);

		Instant  l_start = Instant.ofEpochSecond(10);
		Instant  l_stop  = Instant.ofEpochSecond(100);

		time = new Time(timeID, l_start, l_stop, false, now, task, comment);
	}

	@AfterClass
	public static void afterClass()
	{
		emf.close();
	}

	@Before
	public void setUp()
	{
	}

	@After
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
		Assert.assertEquals(resultingTimes.size(), 1);
		Time resultingTime = resultingTimes.get(0);
		Assert.assertTrue(resultingTime.equals(time));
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
			Assert.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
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
		Assert.assertEquals("Number of times returned", 1, resultingTimes.size());
		Time resultingTime = resultingTimes.get(0);
		Assert.assertTrue(resultingTime.equals(newTime));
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
		Assert.assertEquals("Number of times returned", 0, resultingTimes.size());

		resource = resources.getJerseyTest().target("/sync/times/testman/100").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		resultingTimes = resource.request("application/json").put(Entity.json(timesToSend), returnType);
		Assert.assertEquals("Number of times returned", 1, resultingTimes.size());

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
			Assert.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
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
			Assert.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTimesSync_attackDirtyData()
	{
		List<Time> timesToSend = new ArrayList<Time>();
		User otherUser = new User("innocent", "bystander", "unkown", "", null);
		userdao.add(otherUser);
		Task otherTask = new Task(UUID.randomUUID(), "d", null, false, now, false, otherUser);
		taskdao.add(otherTask);

		Time newTime = new Time(timeID, start, stop, false, now, otherTask, comment);
		timesToSend.add(newTime);
		resource = resources.getJerseyTest().target("/sync/times/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(timesToSend), returnType);
			Assert.fail("Should have thrown exception");
		}
		catch (Exception e)
		{
			Assert.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

}
