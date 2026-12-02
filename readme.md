# Microservicio de GestiÃ³n LogÃ­stica

Este microservicio es el componente inteligente del ecosistema **DonatÃ³n**. Se encarga de la planificaciÃ³n automÃ¡tica de envÃ­os, la asignaciÃ³n de transporte basada en el tipo de carga y el seguimiento del estado de las entregas.

##  Inteligencia de Transporte

El servicio cuenta con un motor de decisiones (`EnvioFactory`) que asigna automÃ¡ticamente el medio de transporte:
- **AÃ‰REO**: Para artÃ­culos crÃ­ticos (ej. Medicamentos).
- **MARÃTIMO**: Para artÃ­culos pesados o voluminosos (ej. Maquinaria).
- **TERRESTRE**: Para artÃ­culos estÃ¡ndar (ej. Ropa, Alimentos).

##  TecnologÃ­as Utilizadas

* **Java 17/21** (Optimizado para entornos modernos).
* **Spring Boot 3.3.x**
* **Spring Cloud OpenFeign**: Para comunicaciÃ³n sÃ­ncrona con el Microservicio de Donaciones.
* **Spring Data JPA**: Persistencia en PostgreSQL.
* **Lombok**: Productividad en el desarrollo.
* **Mockito**: Cobertura de tests unitarios (>60%).

## InstalaciÃ³n y EjecuciÃ³n
Clonar el repositorio.

Navegar a la carpeta del proyecto.

Ejecutar el comando Maven:
```mvn spring-boot:run```

##  ConfiguraciÃ³n y Dependencias

Este microservicio **depende** de que el servicio de Donaciones estÃ© en ejecuciÃ³n.

### Requisitos
1. Crear base de datos en PostgreSQL:
   vsql
   CREATE DATABASE bd_logistica;

# Archivo de ConfiguraciÃ³n (application.yml)
aqui podemos encontrar la configuraxion para la conexion con el microservicio de donaciones
```
spring:
application:
name: donaton-ms-logistica

datasource:

    url: jdbc:postgresql://localhost:5432/bd_logistica
    username: postgres
    password: ${DB_PASSWORD}
    driver-class-name: org.postgresql.Driver

jpa:
hibernate:

      ddl-auto: update
    show-sql: true
    properties:
      hibernate:
        dialect: org.hibernate.dialect.PostgreSQLDialect

donaton:
ms:
donaciones:
url: http://localhost:8081/api/donaciones
cloud:
compatibility-verifier:
enabled: false

server:
port: 8082

```
## Endpoints Principales (API)
1. Registrar DonaciÃ³n
   POST /api/donaciones/crear
   Permite registrar una nueva donaciÃ³n enviando los parÃ¡metros requeridos (tipo, monto, nombre, objeto).

2. Buscador para LogÃ­stica
   GET /api/donaciones/buscar/{palabra}
   Nota: Este endpoint es consumido por el microservicio de LogÃ­stica a travÃ©s de Feign Client para planificar envÃ­os automÃ¡ticos.

3. Actualizar Estado
   PATCH /api/donaciones/{id}/completar
   Cambia el estado de la donaciÃ³n a COMPLETADA una vez que LogÃ­stica confirma la entrega.

## Pruebas Unitarias
Para ejecutar los tests de cobertura y asegurar la calidad del cÃ³digo:
```mvn test ```

##  Cobertura de CÃ³digo con JaCoCo

Este microservicio utiliza **JaCoCo (Java Code Coverage)** para medir la cobertura de las pruebas unitarias y de integraciÃ³n, asegurando que se cumpla con el estÃ¡ndar mÃ­nimo requerido del 60%.

### ðŸ›  Paso a Paso para Inicializar y Ver el Reporte

Sigue estos pasos para ejecutar la suite de pruebas y generar el reporte analÃ­tico y grÃ¡fico:

#### 1. Agregar el Plugin al Proyecto (Ya configurado)
El archivo `pom.xml` incluye el plugin oficial de JaCoCo en la secciÃ³n de construcciÃ³n (`<build>` -> `<plugins>`):
```xml`

    <plugin>
       <groupId>org.jacoco</groupId>
       <artifactId>jacoco-maven-plugin</artifactId>
       <version>0.8.11</version>
       <executions>
           <execution>
               <goals>
                   <goal>prepare-agent</goal>
               </goals>
           </execution>
           <execution>
               <id>report</id>
               <phase>test</phase>
               <goals>
                   <goal>report</goal>
               </goals>
           </execution>
       </executions>
      </plugin> 

## 2. Ejecutar los Tests y Generar las MÃ©tricas

En Windows (PowerShell):

```.\mvnw clean test ```

En Linux / macOS o Git Bash:

```./mvnw clean test```

## Alternativa GrÃ¡fica (IntelliJ IDEA):
Abre la pestaÃ±a lateral Maven âž¡ï¸ Despliega Lifecycle âž¡ï¸ Presiona Ctrl y haz doble clic en clean y luego en test.

Al finalizar con Ã©xito, verÃ¡s el mensaje BUILD SUCCESS en la consola.

## 3. Visualizar el Reporte GrÃ¡fico Interactivos
Una vez finalizados los tests, JaCoCo compila un sitio web local con tablas y grÃ¡ficos de barras de cobertura.

Navega en tu explorador de archivos hasta la siguiente ruta dentro del proyecto:
target/site/jacoco/

Busca y abre el archivo index.html haciendo doble clic (se abrirÃ¡ en tu navegador web como Chrome o Edge).

AhÃ­ podrÃ¡s analizar el desglose detallado por paquetes (controller, service, repository), lÃ­neas ejecutadas y caminos lÃ³gicos cubiertos.
