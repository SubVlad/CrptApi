import java.io.*;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;


public class CrptApi {
    private TimeUnit timeUnit;
    private  int requestLimit;
    private volatile int currentRequestCount = 0;
    private ArrayList<Query> queries;
    public CrptApi(TimeUnit timeUnit,int requestLimit)
    {
        this.timeUnit = timeUnit;
        this.requestLimit = requestLimit;
        this.queries = new ArrayList<Query>();
    }

    public synchronized void createDocument(String object, String signature)
    {
        //определяется порядок запроса в очереди. Если он выйдет за пределы допустимого,
        //то метод будет ждать
        Query query = new Query();
        queries.add(query);
        currentRequestCount ++;
        synchronized (query){
            while(currentRequestCount > requestLimit) {
                try {
                    query.wait();
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            query.doCreate(object, signature);
            queries.remove(query);
        }
        currentRequestCount --;
    }

    static class Query{
        final String TYPE = "LP_INTRODUCE_GOODS";

        private void doCreate(String object, String signature){
            try {
                //авторизируемся curl-запросом, получаем пару uuid-data
                String Demo_Command = "curl -v https://ismp.crpt.ru/api/v3/auth/cert/key";
                ProcessBuilder Process_Builder = new ProcessBuilder(Demo_Command.split(" "));
                Process Demo_process = Process_Builder.start();
                InputStream Input_Stream = Demo_process.getInputStream();
                Demo_process.waitFor();
                BufferedReader reader = new BufferedReader(new InputStreamReader(Input_Stream));
                String output1 = "";
                for (String line; (line = reader.readLine()) != null; ) {
                    output1 = line;
                    System.out.println(line);
                }
                //экранируем кавычки в полученном JSON. В Windows не рекомендуется использовать одинарные кавычки
                //с двойными. Вместо этого рекомендуется использовать двойные кавычки с экранированными кавычками,
                //что и обусловило следующий шаг
                output1 = output1.replace("\"", "\\\"");
                String[] str = output1.split(",")[0].split(":");
                String uuid = str[1].replace("\\\"", ""); // убираем экранированную кавычку
                System.out.println(uuid);
                reader.close();
                //отправляем следующий curl-запрос для получения токена,
                //в который мы помещаем полученную ранее пару uuid-data
                Process_Builder.command(
                        new String[]{"curl", "--insecure", "--no-keepalive",
                                "-m", "5", "-X", "POST", "-v",
                                "-H", "\"Content-Type: application/json\"",
                                "-d", "\"" + output1 + "\"",
                                "https://ismp.crpt.ru/api/v3/auth/cert/key"});
                Demo_process = Process_Builder.start();
                Input_Stream = Demo_process.getInputStream();
                reader = new BufferedReader(new InputStreamReader(Input_Stream));
                for (String line; (line = reader.readLine()) != null; ) {
                    output1 = line;
                    System.out.println(line);
                }
                //Так как я не могу войти на сайты https://ismp.crpt.ru/api/v3 и https://markirovka.demo.crpt.tech,
                //я не могу зарегестрироваться на сервисе ГИС МТ, из-за чего я не могу получать токены на своем компьютере.
                //в связи с этим вынужден признать, что весь дальнейший код я пишу вслепую.

                //в этот момент гипотетически я получаю токен. В output1 записывается весь полученный с сервера JSON.
                //Последнее слово в нем - и есть токен
                String token;
                str = output1.split(":");
                token = str[str.length - 1];
                token = token.replace("\"", "");
                token = token.replace("}", ""); // убрать скобку в конце

                //в качестве метода из API был выбран метод из главы 2.1.7 "Единый метод создания документов"

                //прежде чем приступить к следующему этапу, надо получить из принятого в параметре JSON-объекта
                //наименование товарной группы, так как оно участвует в создании curl-запроса.

                //сперва экранируем кавычки в исходном документе
                object.replace("\"", "\\\"");
                //затем получим наименование товарной группы
                str = object.split(":");
                String productType = str[3];
                productType = productType.replace("\\\"", "");//убрать экранированные кавычки
                productType = productType.replace("signature", "");//убрать слово signature
                productType = productType.replace(",", "");//убрать запятую, которая стояла между наименованием и словом signature

                //наименование товарной группы получено. Теперь надо сформировать JSON-строку, которая будет
                //вставляться командой -d в curl-запросе.
                //в этот JSON надо вставить принятый в параметре документ товара, тип документа и подпись
                String dataBinary = "\"{\\\"product_document\\\":" + object + "," +
                        "\\\"document_format\\\":\\\"MANUAL\\\", \\\"type\\\": \\\"" + TYPE + "\\\"," +
                        "\\\"signature\\\":\\\"" + signature + "\\\"}\"";

                reader.close();
                Process_Builder.command(
                        new String[]{"curl", "--insecure", "--no-keepalive",
                                "-m", "5", "-X", "POST", "-v",
                                "-H", "\"Content-Type: application/json\"",
                                "-H", "\"'Authorization: Bearer " + token + "\"",
                                "-d", dataBinary,
                                "https://ismp.crpt.ru/api/v3/auth/cert/key/api/v3/lk/documents/create?pg="
                                        + productType});
                Demo_process = Process_Builder.start();
                Input_Stream = Demo_process.getInputStream();
                reader = new BufferedReader(new InputStreamReader(Input_Stream));
                for (String line; (line = reader.readLine()) != null; ) {
                    System.out.println(line);
                }
                Demo_process.destroy();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}