package se.solit.timeit.dao;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Query;


import se.solit.timeit.entities.LoginKey;

public class LoginKeyDAO
{

	private final EntityManagerFactory	emf;

	public LoginKeyDAO(EntityManagerFactory emf)
	{
		this.emf = emf;
	}

	public LoginKey getByID(UUID uuid)
	{
		EntityManager em = emf.createEntityManager();
		LoginKey loginKey = em.find(LoginKey.class, uuid.toString());
		em.close();
		return loginKey;
	}

	public void add(LoginKey loginKey)
	{
		try (EntityManager em = emf.createEntityManager())
		{
			em.getTransaction().begin();
			em.persist(loginKey);
			em.getTransaction().commit();
		}
	}

	public void delete(LoginKey loginKey)
	{
		try(EntityManager em = emf.createEntityManager())
		{
			em.getTransaction().begin();
			em.remove(em.getReference(LoginKey.class, loginKey.getId().toString()));
			em.getTransaction().commit();
		}
	}

	public void removeOld(Duration duration)
	{
		EntityManager em = emf.createEntityManager();
		em.getTransaction().begin();
		Query query = em.createQuery("DELETE FROM LoginKey k WHERE k.lastChange < :point");
		ZonedDateTime pointInTime = ZonedDateTime.now().minus(duration);
		query.setParameter("point", Instant.from(pointInTime).getEpochSecond());
		query.executeUpdate();
		em.getTransaction().commit();
		em.close();
	}

}
