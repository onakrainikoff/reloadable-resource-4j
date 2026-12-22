[English](./README.md) | **Русский**

# reloadable-resource-4j
[![](https://jitpack.io/v/onakrainikoff/reloadable-resource-4j.svg)](https://jitpack.io/#onakrainikoff/reloadable-resource-4j)

`reloadable-resource-4j` библиотека на Java, реализующая паттерн самоперезагружаемых ресурсов.

## Основные возможности
- Периодическая проверка изменений ресурса по времени его последней модификации.
- Загрузка данных из файлов, ресурсов `classpath`, HTTP-эндпоинтов и любых других пользовательских источников.
- Распаковка архивов `.zip` и `.gz`.
- Преобразование загруженных данных в Java-типы с помощью встроенных или пользовательских мапперов.
- Механизм слушателей для отслеживания событий перезагрузки данных.


## Требования

- Java 11 или новее.

## Установка

Maven:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>
```

```xml
<dependency>
    <groupId>com.github.onakrainikoff</groupId>
    <artifactId>reloadable-resource-4j</artifactId>
    <version>1.2.1</version>
</dependency>
```

Gradle:

```groovy
repositories {
    mavenCentral()
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.onakrainikoff:reloadable-resource-4j:1.2.1'
}
```

## Использование

### Загрузка из файла

```java
ReloadableResource<String> resource = new ReloadableResource<>(
        "application-data",
        new FileDataLoader<>("/opt/service/data.txt", new StringDataMapper()),
        30, TimeUnit.SECONDS);

ReloadableData<String> data = resource.getData();
String value = data.getValue(); // or just resource.getDataValue()
```

`FileDataLoader` отслеживает изменения по времени модификации файла. Файлы с расширением `.zip` или `.gz` распаковываются перед передачей в маппер.

### Загрузка из Classpath

```java
ReloadableResource<String> resource = new ReloadableResource<>(
        "application-data",
        new FileDataLoader<>("classpath:data.txt", new StringDataMapper()),
        30, TimeUnit.SECONDS);

ReloadableData<String> data = resource.getData();
String value = data.getValue(); // or just resource.getDataValue()
```

`FileDataLoader` не может отслеживать изменения ресурсов в `classpath`. Фактически данные такого ресурса загружаются только один раз — при первом обращении.

### Загрузка по HTTP

```java
ReloadableResource<String> resource = new ReloadableResource<>(
        "application-data",
        new HttpDataLoader<>("https://example.com/data.txt", new StringDataMapper()),
        30, TimeUnit.SECONDS);

ReloadableData<String> data = resource.getData();
String value = data.getValue(); // or resource.getDataValue()
```

`HttpDataLoader` отправляет GET-запросы и передаёт время последнего изменения в заголовке `If-Modified-Since`. При получении ответа `304 Not Modified` текущее загруженное значение остаётся без изменений.

HTTP-loader можно создать с передачей Map заголовков, которые будут включаться в каждый запрос. Заголовки можно использовать для аутентификации, согласования содержимого или других целей:

```java
Map<String, String> headers = Map.of(
    "Authorization", "Bearer <token>",
    "Accept", "application/json"
);

HttpDataLoader<String> dataLoader= new HttpDataLoader<>("https://example.com/data.txt", new StringDataMapper(), headers);
```

HTTP-loader также можно создать с передачей переиспользуемого экземпляра Apache `CloseableHttpClient`; если клиент не передан, то для каждого запроса будет создаваться и закрываться экземпляр дефолтного клиента:

```java
CloseableHttpClient customHttpClient = HttpClientBuilder.create().build();
HttpDataLoader<String> dataLoader= new HttpDataLoader<>("https://example.com/data.txt", new StringDataMapper(), customHttpClient);
```
### Пользовательский data loader

Для других источников данных реализуйте интерфейс `DataLoader` с методом `load()`, который возвращает экземпляр `ReloadableData<T>`. Метод `load()` принимает последнее известное время модификации ресурса — его можно использовать, чтобы определить, изменился ли ресурс.

```java
DataLoader<String> customDataLoader = new DataLoader<>() {
    @Override
    public ReloadableData<String> load(LocalDateTime lastModified) {
        // custom implementation of data loading logic
    }
};
```

### Маппинг данных

Готовые DataMapper из коробки:

| Mapper | Result |
|---|---|
| `JsonNodeDataMapper` | Маппер для чтения контента как JSON в виде Jackson `JsonNode`|
| `JsonObjectDataMapper<T>` | Маппер для чтения контента как JSON с десериализацией в Java тип|
| `PropertiesDataMapper` | Маппер для чтения контента как `java.util.Properties` |
| `StringDataMapper` | Маппер для чтения контента как `String` |
| `StringListDataMapper` | Маппер для чтения контента как `List<String>` строк |
| `InputStreamDataMapper` | Маппер-обертка для получения input stream. |

Для пользовательского маппинга реализуйте интерфейс `DataMapper<F, T>` или унаследуйтесь от класса `BaseDataMapper<F, T>`.

Кроме того, вы можете объединять несколько мапперов с помощью метода `andThen()` интерфейса `DataMapper`:

```java
DataMapper<String, Integer> mapperFirst = new BaseDataMapper<>() {
    @Override
    public Integer map(String dataFrom) {
        return Integer.parseInt(dataFrom);
    }
};

DataMapper<Integer, Integer> mapperSecond = new BaseDataMapper<>() {
    @Override
    public Integer map(Integer dataFrom) {
        return dataFrom * 2;
    }
};

DataMapper<Integer, String> mapperThird = new BaseDataMapper<>() {
    @Override
    public String map(Integer dataFrom) {
        return String.valueOf(dataFrom);
    }
};

DataMapper<String, String> dataMapper = mapperFirst.andThen(mapperSecond).andThen(mapperThird);

ReloadableData<String> data = new ReloadableData<>(LocalDateTime.now(), "5");
ReloadableData<String> data2 = dataMapper.apply(data);
assertEquals("10", data2.getValue());
``` 

### Отслеживание событий перезагрузки данных

Для отслеживания событий перезагрузки данных реализуйте интерфейс `ReloadableListener` с методом `onReload()`, который будет вызываться после каждой попытки перезагрузки:

```java
ReloadableListener listener = (name, loader, oldValue, newValue, error, elapsedMs) -> {
    if (error != null) {
        System.err.println("Reload failed for " + name + ": " + error.getMessage());
    } else if (newValue != null) {
        System.out.println("Updated " + name + " in " + elapsedMs + " ms");
    }
};

ReloadableResource<String> resource = new ReloadableResource<>(
        "application-data",
        new FileDataLoader<>("/opt/service/data.txt", new StringDataMapper()),
        15,
        TimeUnit.SECONDS,
        listener);
```

### Асинхронное получение загруженных данных

Вместо вызовов `ReloadableResource.getData()` или `ReloadableResource.getDataValue()` вы можете использовать слушатели `SetNewDataTo`/`SetNewDataValueTo`/`SetNewAndOldDataTo`/`SetNewAndOldDataValueTo`:

```java
Consumer<ReloadableData<String>> consumer = new Consumer<>() {
    @Override
    public void accept(ReloadableData<String> reloadableData) {
        // ...
    }
};

ReloadableResource<String> resource = new ReloadableResource<>(
        "application-data",
        new FileDataLoader<>("/opt/service/data.txt", new StringDataMapper()),
        15,
        TimeUnit.SECONDS, 
        new SetNewDataTo(consumer));
```

### Управляемый старт загрузки данных:

`ReloadableResource` выполняет первую загрузку данных и запускает периодическую перезагрузку по расписанию прямо при создании экземпляра в текущем потоке. Если вы хотите управлять этим процессом самостоятельно, используйте вместо него `ManagedReloadableResource`:

```java
ManagedReloadableResource<String> resource = new ManagedReloadableResource<>(
        "application-data",
        new FileDataLoader<>("/opt/service/data.txt", new StringDataMapper()),
        30, TimeUnit.SECONDS);
Future<ReloadableData<String>> dataFuture = resource.loadAsync();

// ....

ReloadableData<String> data = dataFuture.get(); 
// or
// dataFuture.get();
// resource.getData()

resource.startScheduling(0);
```

Вызов `load()` выполняет загрузку данных в текущем потоке и возвращает `ReloadableData<T>` или выбрасывает исключение.

Вызов `loadAsync()` выполняет загрузку данных асинхронно и возвращает Future. Метод `Future.get()` возвращает `ReloadableData<T>` или выбрасывает исключение.

Вызов `startScheduling(long initialDelay)` запускает периодическую перезагрузку по расписанию с начальной задержкой.

### Shutdown

Когда resource больше не нужен или при завершении работы приложения, вызовите метод `shutdown()` у экземпляра `ReloadableResource`:

```java
Runtime.getRuntime().addShutdownHook(new Thread(resource::shutdown));
```

## Зависимости

| Dependency | Version | Purpose |
|---|---:|---|
| `org.apache.commons:commons-lang3` | `3.18.0` |
| `commons-io:commons-io` | `2.16.1` |
| `org.apache.httpcomponents.client5:httpclient5` | `5.6.5` |
| `com.fasterxml.jackson.core:jackson-databind` | `2.22.4` |

## Лицензия

Этот проект распространяется под лицензией Apache License 2.0. Подробнее см. в файле [LICENSE](LICENSE).