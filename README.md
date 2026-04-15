# LogScope Analyzer

Servlet-based web application for analyzing uploaded log files, including `.gz` compressed logs.

## Features

- Upload `.gz`, `.log`, or `.txt` files
- Count log level frequency: `ERROR`, `WARN`, `INFO`, `DEBUG`, `TRACE`, `FATAL`
- Group repeated exceptions and errors by frequency
- Click a grouped error to inspect:
  - log line number
  - raw error block
  - stack trace source file
  - source line number
  - class reference

## Tech Stack

- Java 17
- Jakarta Servlet
- Apache Tomcat 10
- HTML
- CSS
- JavaScript

## Project Structure

```text
log/
  src/com/bhuvan/loganalyzer/
    model/
    service/
    servlet/
  webapp/
    assets/
    WEB-INF/
    index.html
  build.sh
  README.md
```

## Build

```bash
cd /home/bhuvan/Documents/log
chmod +x build.sh
./build.sh
```

## Deploy To Netlify

This project cannot be deployed to Netlify as a Java Servlet app. Netlify does not run servlet containers, so the Netlify version uses:

- static frontend files built into `dist/`
- a serverless function at `/api/analyze`

Build the Netlify package locally:

```bash
cd /home/bhuvan/Documents/log
npm run build
```

Files added for Netlify deployment:

- `netlify.toml`
- `netlify/functions/analyze.mjs`
- `scripts/prepare-netlify.mjs`
- `package.json`

In Netlify site settings, configure these environment variables:

```text
GROQ_API_KEY=your-groq-api-key
GROQ_MODEL=llama-3.3-70b-versatile
```

Then deploy the repository root `/home/bhuvan/Documents/log` to Netlify. Netlify will run `npm run build`, publish `dist/`, and serve the API from the serverless function path `/api/analyze`.

## AI Fix Guidance With Groq

To generate fix suggestions for all grouped errors, configure a Groq API key on the Tomcat server before startup:

```bash
export GROQ_API_KEY="your-groq-api-key"
export GROQ_MODEL="llama-3.3-70b-versatile"
```

You can also pass them as JVM properties:

```bash
-Dgroq.api.key=your-groq-api-key
-Dgroq.model=llama-3.3-70b-versatile
```

Without `GROQ_API_KEY`, the app falls back to the built-in guide library.

## Deploy To Tomcat

After building, copy the app into Tomcat webapps:

```bash
rm -rf /home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52/webapps/logscope
cp -r /home/bhuvan/Documents/log/webapp /home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52/webapps/logscope
```

Then start Tomcat:

```bash
/home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52/bin/startup.sh
```

Open:

```text
http://localhost:8080/logscope/
```
HashMap   → flexible ✅ nullHashMap   → flexible ✅ null


## Notes

- `.gz` uploads are useful because production logs can be large, and compression reduces transfer size.
- Stack frame extraction works best with standard Java stack traces like `at com.app.Service.run(Service.java:42)`.



 Start the Server
    
  cd /home/bhuvan/Documents/log
  ./build.sh
  cp -r /home/bhuvan/Documents/log/webapp /home/bhuvan/Documents/tomcat/apache-
  tomcat-10.1.52/webapps/logscope
  /home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52/bin/catalina.sh run

 Stop the Server

/home/bhuvan/Documents/tomcat/apache-tomcat-10.1.52/bin/shutdown.sh



