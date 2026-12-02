package se.solit.timeit.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.TypedQuery;
import se.solit.timeit.entities.Task;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class TaskDAO
{
	private final EntityManagerFactory emf;

	public TaskDAO(final EntityManagerFactory entityManagerFactory)
	{
		emf = entityManagerFactory;
	}

	public final void update(final Task task) throws SQLException
	{
		try (EntityManager em = emf.createEntityManager())
		{
			final Task existingTask = getByID(task.getID());
			manageRecursion(existingTask, task, em);
			em.getTransaction().begin();
			if (isChangedAfterExisting(task, existingTask))
			{
				em.merge(task);
			}
			em.getTransaction().commit();
		}
	}

	private void manageRecursion(Task existingTask, Task task, EntityManager em) throws SQLException
	{
		Task junction = findChildParent(existingTask, task);
		if (junction != null)
		{
			Task modifiedTask = junction.withParent(existingTask.getParent());
			em.merge(modifiedTask);
		}
	}

	private Task findChildParent(Task existingTask, Task task)
	{
		Task parent = task.getParent();
		if (parent != null)
		{
			if (existingTask.getID().equals(parent.getID()))
			{
				return task;
			}
			else
			{
				return findChildParent(existingTask, parent);
			}
		}
		return parent;
	}

	public final void add(final Task task)
	{

		try (EntityManager em = emf.createEntityManager())
		{
			em.getTransaction().begin();
			em.persist(task);
			em.getTransaction().commit();
		}
	}

	public Task getByID(String id)
	{
		EntityManager em   = emf.createEntityManager();
		Task          task = em.find(Task.class, id);
		em.close();
		return task;
	}

	public final Task getByID(final UUID id)
	{
		return getByID(id.toString());
	}

	public Collection<Task> getAllTasks(String username)
	{
		ZoneId zone = ZonedDateTime.now().getZone();
		return getAllTasks(username, Instant.ofEpochSecond(0).atZone(zone));
	}

	public Collection<Task> getAllTasks(String username, ZonedDateTime since)
	{
		EntityManager em          = emf.createEntityManager();
		long          pointInTime = Instant.from(since).getEpochSecond();
		List<Task>    tasks       = iGetTasks(username, em, false, pointInTime);
		tasks.addAll(iGetTasks(username, em, true, pointInTime));
		em.close();
		return tasks;
	}

	public final List<Task> getTasks(final String username) throws SQLException
	{
		EntityManager em    = emf.createEntityManager();
		List<Task>    tasks = iGetTasks(username, em, false, 0);
		em.close();
		return tasks;
	}

	static List<Task> iGetTasks(final String username, EntityManager em, boolean deleted, long since)
	{
		TypedQuery<Task> getQuery = em
				.createQuery(
						"SELECT t FROM Task t WHERE t.owner.username = :username AND t.deleted = :deleted AND t.lastChange>=:change",
						Task.class);
		getQuery.setParameter("username", username);
		getQuery.setParameter("deleted", deleted);
		getQuery.setParameter("change", since);
		return getQuery.getResultList();
	}

	public final void updateOrAdd(final Task[] taskArray) throws SQLException
	{

		if (taskArray.length > 0)
		{

			Collection<Task> unAddedTasks = new ArrayList<>();
			for (final Task task : taskArray)
			{
				final Task existingTask = getByID(task.getID());
				if (hasUnknownParent(task))
				{
					unAddedTasks.add(task);
				}
				else
				{
					if (existingTask != null)
					{
						update(task);
					}
					else
					{
						add(task);
					}
				}
			}
			if (taskArray.length != unAddedTasks.size())
			{
				updateOrAdd(unAddedTasks.toArray(new Task[unAddedTasks.size()]));
			}
		}
	}

	private boolean hasUnknownParent(final Task task)
	{
		return task.getParent() != null && getByID(task.getParent().getID()) == null;
	}

	private boolean isChangedAfterExisting(final Task task, final Task existingTask)
	{
		return !existingTask.equals(task) && (task.getLastChange().isAfter(existingTask.getLastChange()));
	}

	public List<Task> getTasks(String username, Task parent, boolean includeDeleted)
	{
		EntityManager    em = emf.createEntityManager();
		TypedQuery<Task> getQuery;
		if (parent == null)
		{
			getQuery = em
					.createQuery(
							"SELECT t FROM Task t WHERE t.owner.username = :username AND t.deleted = :deleted AND t.parent IS NULL",
							Task.class);
		}
		else
		{
			getQuery = em
					.createQuery(
							"SELECT t FROM Task t WHERE t.owner.username = :username  AND t.deleted = :deleted AND t.parent = :parent",
							Task.class);
			getQuery.setParameter("parent", parent);
		}
		getQuery.setParameter("username", username);
		getQuery.setParameter("deleted", includeDeleted);
		return new ArrayList<>(getQuery.getResultList());
	}

	public void delete(Task task2)
	{

		Task updatedTask = task2.withDeleted(true);
		try (EntityManager em = emf.createEntityManager())
		{
			em.getTransaction().begin();
			em.merge(updatedTask);
			List<Task> tasks = getNotDeletedChildren(updatedTask, em);
			for (Task task : tasks)
			{

				Task newParent = task2.getParent();
				Task movedTask = task.withParent(newParent);
				em.merge(movedTask);
			}
			em.getTransaction().commit();
		}
	}

	private List<Task> getNotDeletedChildren(Task task2, EntityManager em)
	{
		TypedQuery<Task> getQuery = em.createQuery(
				"SELECT t FROM Task t WHERE t.parent = :parent AND t.deleted = false", Task.class);
		getQuery.setParameter("parent", task2);
		return getQuery.getResultList();
	}

}
