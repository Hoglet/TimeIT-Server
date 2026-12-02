package se.solit.timeit.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import se.solit.timeit.entities.Role;

import java.util.Collection;

public class RoleDAO
{
	private final EntityManagerFactory entityManagerFactory;

	public RoleDAO(EntityManagerFactory emf)
	{
		entityManagerFactory = emf;
	}

	public final void add(final Role role)
	{

		try (EntityManager em = entityManagerFactory.createEntityManager())
		{
			em.getTransaction().begin();
			em.persist(role);
			em.getTransaction().commit();
		}
	}

	public final Role get(final String string)
	{
		EntityManager em = entityManagerFactory.createEntityManager();
		em.getTransaction().begin();
		Role role = em.find(Role.class, string);
		em.getTransaction().commit();
		em.close();
		return role;
	}

	@SuppressWarnings("unchecked")
	public Collection<Role> getRoles()
	{
		EntityManager    em     = entityManagerFactory.createEntityManager();
		Collection<Role> result = em.createQuery("SELECT u FROM Role u").getResultList();
		em.close();
		return result;
	}

}
