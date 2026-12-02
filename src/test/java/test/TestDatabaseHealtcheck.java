package test;

import java.util.Collection;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import se.solit.timeit.application.DatabaseHealthCheck;
import se.solit.timeit.dao.RoleDAO;
import se.solit.timeit.entities.Role;

import com.codahale.metrics.health.HealthCheck.Result;

public class TestDatabaseHealtcheck
{
	private final static EntityManagerFactory	emf	= Persistence.createEntityManagerFactory("test");	;

	@Before
	public void setUp() throws Exception
	{
	}

	@After
	public void tearDown() throws Exception
	{
		RoleDAO roleDao = new RoleDAO(emf);
		Collection<Role> roles = roleDao.getRoles();
		EntityManager em = emf.createEntityManager();
		em.getTransaction().begin();
		for (Role role : roles)
		{
			em.remove(em.getReference(Role.class, role.getName()));
		}
		em.getTransaction().commit();
	}

	@AfterClass
	public static void afterClass()
	{
		emf.close();
	}

	@Test
	public final void testCheck_noDataInDatabase() throws Exception
	{
		DatabaseHealthCheck hc = new DatabaseHealthCheck(emf);
		// io.dropwizard.metrics 4.x Result includes a timestamp in equals; assert on health + message
		Result result = hc.check();
		Assert.assertFalse(result.isHealthy());
		Assert.assertEquals("No roles in database", result.getMessage());
	}

	@Test
	public final void testCheck_noDatabase() throws Exception
	{
		RoleDAO roleDao = new RoleDAO(emf);
		roleDao.add(new Role("Admin"));
		DatabaseHealthCheck hc = new DatabaseHealthCheck(emf);
		// io.dropwizard.metrics 4.x Result includes a timestamp in equals; assert on health, not object equality
		Assert.assertTrue(hc.check().isHealthy());
	}
}
