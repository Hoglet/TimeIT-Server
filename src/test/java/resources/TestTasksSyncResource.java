package resources;

import io.dropwizard.testing.junit5.DropwizardExtensionsSupport;
import io.dropwizard.testing.junit5.ResourceExtension;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.TypedQuery;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.client.Entity;
import jakarta.ws.rs.client.WebTarget;
import jakarta.ws.rs.core.GenericType;
import org.glassfish.jersey.client.ClientProperties;
import org.glassfish.jersey.client.authentication.HttpAuthenticationFeature;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import se.solit.timeit.application.MyAuthenticator;
import se.solit.timeit.dao.TaskDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Task;
import se.solit.timeit.entities.User;
import se.solit.timeit.resources.TasksSyncResource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ExtendWith(DropwizardExtensionsSupport.class)
public class TestTasksSyncResource
{

	private static final UUID                 childID    = UUID.randomUUID();
	private static final UUID                 parentID   = UUID.randomUUID();
	private static final String               TESTMAN_ID = "testman";
	private static final EntityManagerFactory emf        = Persistence.createEntityManagerFactory("test");
	private static final UserDAO              userdao    = new UserDAO(emf);
	private static final TaskDAO              taskdao    = new TaskDAO(emf);
	private static       User                 user;
	private static       Task                 task;

	private static final GenericType<List<Task>>            returnType      = new GenericType<>()
	{
	};
	private static final org.glassfish.hk2.utilities.Binder myAuthenticator = new TestAuthInjectableProvider.Binder(new MyAuthenticator(emf));


	public static final ResourceExtension resources = ResourceExtension.builder()
																	   .addProvider(myAuthenticator)
																	   .addResource(new TasksSyncResource(emf))
																	   .addProperty(ClientProperties.FOLLOW_REDIRECTS, false)
																	   .setTestContainerFactory(new org.glassfish.jersey.test.grizzly.GrizzlyTestContainerFactory())
																	   .build();

	@BeforeAll
	public static void beforeClass()
	{
		user = new User(TESTMAN_ID, TESTMAN_ID, "password", "", new ArrayList<>());
		userdao.add(user);
		task = new Task(UUID.randomUUID(), "Task1", null, user);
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
		TypedQuery<Task> getQuery = em.createQuery("SELECT t FROM Task t", Task.class);
		List<Task>       tasks    = getQuery.getResultList();
		for (Task task : tasks)
		{
			em.remove(task);
		}
		em.getTransaction().commit();
		// em.close();
	}

	@Test
	public void testTasksGet()
	{
		taskdao.add(task);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		List<Task> resultingTasks = resource.request("application/json").get(returnType);

		Assertions.assertEquals(1, resultingTasks.size());
		Task resultingTask = resultingTasks.getFirst();
		Assertions.assertEquals(resultingTask, task);
	}

	@Test
	public void testTasksGet_deleted()
	{
		Task task2 = new Task(UUID.randomUUID(), "Task1", null, Instant.now(), true, user);
		taskdao.add(task2);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		List<Task> resultingTasks = resource.request("application/json").get(returnType);

		Assertions.assertEquals(1, resultingTasks.size());
		Task resultingTask = resultingTasks.getFirst();
		Assertions.assertEquals(resultingTask, task2);
	}

	@Test
	public void testTasksSync()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       newTask     = new Task(parentID, "newTask", null, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(1, resultingTasks.size(), "Number of tasks returned");
	}

	@Test
	public void testTasksSync_deleted()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       newTask     = new Task(parentID, "newTask", null, Instant.now(), true, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(1, resultingTasks.size(), "Number of tasks returned");
	}

	@Test
	public void testTasksSync_invalidDataAttack()
	{
		List<Task> tasksToSend = new ArrayList<>();
		User       otherUser   = new User("innocent", "bystander", "unkown", "", null);
		Task       newTask     = new Task(parentID, "newTask", null, otherUser);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(tasksToSend), returnType);
			Assertions.fail("Should have thrown exception");
		} catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTasksSync_accessingOtherUser()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       newTask     = new Task(parentID, "newTask", null, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/otherman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(tasksToSend), returnType);
			Assertions.fail("Should have thrown exception");
		} catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTasksSync_advanced1()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       parent      = new Task(parentID, "parent", null, user);
		Task       child       = new Task(childID, "child", parent, user);
		tasksToSend.add(child);
		tasksToSend.add(parent);

		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(2, resultingTasks.size(), "Number of tasks returned");
	}

	@Test
	public void testTasksSync_advanced2()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       parent      = new Task(parentID, "parent", null, user);
		Task       child       = new Task(childID, "child", parent, user);
		tasksToSend.add(parent);
		tasksToSend.add(child);

		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(2, resultingTasks.size(), "Number of tasks returned");
	}

	/**/
	@Test
	public void testTasksSyncRanged()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Instant    changeTime2 = Instant.ofEpochSecond(100);
		Task       newTask     = new Task(parentID, "newTask", null, changeTime2, false, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman/100").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(1, resultingTasks.size(), "Number of tasks returned");

		resource = resources.getJerseyTest().target("/sync/tasks/testman/101").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		resultingTasks = resource.request("application/json")
								 .put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(0, resultingTasks.size(), "Number of tasks returned");

	}

	@Test
	public void testTasksSyncRanged_deleted()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       newTask     = new Task(parentID, "newTask", null, Instant.now(), true, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman/0").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(1, resultingTasks.size(), "Number of tasks returned");
	}

	@Test
	public void testTasksSyncRanged_invalidDataAttack()
	{
		List<Task> tasksToSend = new ArrayList<>();
		User       otherUser   = new User("innocent", "bystander", "unkown", "", null);
		Task       newTask     = new Task(parentID, "newTask", null, otherUser);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman/0").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(tasksToSend), returnType);
			Assertions.fail("Should have thrown exception");
		} catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTasksSyncRanged_accessingOtherUser()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       newTask     = new Task(parentID, "newTask", null, user);
		tasksToSend.add(newTask);
		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/otherman/0").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));
		try
		{
			resource.request("application/json").put(Entity.json(tasksToSend), returnType);
			Assertions.fail("Should have thrown exception");
		} catch (Exception e)
		{
			Assertions.assertEquals(401, ((WebApplicationException) e).getResponse().getStatus());
		}
	}

	@Test
	public void testTasksSyncRanged_advanced1()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       parent      = new Task(parentID, "parent", null, user);
		Task       child       = new Task(childID, "child", parent, user);
		tasksToSend.add(child);
		tasksToSend.add(parent);

		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman/0").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(2, resultingTasks.size(), "Number of tasks returned");
	}

	@Test
	public void testTasksSyncRanged_advanced2()
	{
		List<Task> tasksToSend = new ArrayList<>();
		Task       parent      = new Task(parentID, "parent", null, user);
		Task       child       = new Task(childID, "child", parent, user);
		tasksToSend.add(parent);
		tasksToSend.add(child);

		WebTarget resource = resources.getJerseyTest().target("/sync/tasks/testman/0").property(org.glassfish.jersey.client.ClientProperties.FOLLOW_REDIRECTS, java.lang.Boolean.FALSE);
		resource.register(HttpAuthenticationFeature.basic(TESTMAN_ID, "password"));

		List<Task> resultingTasks = resource.request("application/json")
											.put(Entity.json(tasksToSend), returnType);
		Assertions.assertEquals(2, resultingTasks.size(), "Number of tasks returned");
	}

}
