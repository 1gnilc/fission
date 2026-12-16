# Shared Server vocabulary

## Access

- **Authentication** establishes who initiated an access.
- **Authorization** determines whether that identity may access the target.
- **Access Identity** represents the actor, including anonymous visitors and system identities.
- **Access Target** is the protected operation or resource.
- **Access Environment** is the setting in which access occurs, such as a web request or a scheduled task.
- **Access Context** is the set of facts about the identity, target, and environment for one decision.
- **Granted Permission** is a permission the identity has. A **Required Permission** is one the target demands.
- **Public Access Permission** is available to everyone, including anonymous visitors.
- **Permission Resolution** identifies the granted and required permissions. **Permission Checking** compares them.
- **Access Decision** is the authorization result. **Access Denied Handling** is the response to a denial.

## Images

- A **Managed Image** is an uploaded image confirmed for application use.
- An **Image Object Key** identifies the stored image independently of its public URL.

## Settings and input

- A **Setting** is a named business rule configurable at runtime, distinct from deployment configuration.
- A **Client Business String** is text whose exact submitted form matters. An empty string, whitespace, and an absent value can carry different meanings.
