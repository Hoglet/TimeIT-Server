package se.solit.timeit.application;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.Query;
import se.solit.timeit.dao.RoleDAO;
import se.solit.timeit.dao.UserDAO;
import se.solit.timeit.entities.Role;
import se.solit.timeit.entities.User;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

public class Database
{

	private final DatabaseConfiguration conf;

	public Database(DatabaseConfiguration conf2)
	{
		conf = conf2;
	}

	public EntityManagerFactory createJpaPersistFactory()
	{
		Map<String, String> props = new HashMap<>();
		props.put("jakarta.persistence.jdbc.url", conf.getUrl());
		props.put("jakarta.persistence.jdbc.user", conf.getUser());
		props.put("jakarta.persistence.jdbc.password", conf.getPassword());
		props.put("jakarta.persistence.jdbc.driver", conf.getDriverClass());
		props.put("jakarta.persistence.schema-generation.database.action", "create");
		if (isH2(conf))
		{
			props.put("eclipselink.target-database", H2DatabasePlatform.class.getName());
		}
		EntityManagerFactory emf = Persistence.createEntityManagerFactory("Default", props);
		populateTables(emf);
		cleanData(emf);
		updateDatabase(emf);
		return emf;
	}

	private static boolean isH2(DatabaseConfiguration conf)
	{
		String driverClass = conf.getDriverClass();
		String url = conf.getUrl();
		return (driverClass != null && driverClass.equals("org.h2.Driver"))
			|| (url != null && url.startsWith("jdbc:h2"));
	}

	private void updateDatabase(EntityManagerFactory emf)
	{
		EntityManager em = emf.createEntityManager();
		em.getTransaction().begin();
		Query query = em.createNativeQuery("ALTER TABLE time ADD COLUMN IF NOT EXISTS  comment VARCHAR ");
		query.executeUpdate();
		em.getTransaction().commit();
	}

	private void cleanData(EntityManagerFactory emf)
	{
		EntityManager em = emf.createEntityManager();
		em.getTransaction().begin();
		Query query = em.createQuery("DELETE FROM Time t WHERE t.stop < (t.start +15) ");
		query.executeUpdate();
		em.getTransaction().commit();
	}

	private void populateTables(EntityManagerFactory emf)
	{
		RoleDAO roleDAO = new RoleDAO(emf);
		if (roleDAO.get(Role.ADMIN) == null)
		{
			Role role = new Role(Role.ADMIN);
			roleDAO.add(role);
			Collection<Role> roles = new ArrayList<>();
			roles.add(role);
			User    user    = new User("admin", "", "admin", "", roles);
			UserDAO userDAO = new UserDAO(emf);
			userDAO.add(user);
		}
	}
}
