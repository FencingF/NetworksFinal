**Morse Code Communicator**

This program allows for two computers to communicate with each other using morse code.

The computers are able to both send text to each other, and execute commands on the receiving computer.

---

**For example:**

Speaking Computer: .... . .-.. .-.. --- / .-- --- .-. .-.. -..

Receiving Computer: Translation: Hello World

Speaking Computer: "ps start chrome" **(Strings that start with "PS" are executed as PowerShell commands)**

Receiving Computer: \*starts chrome application\*

---

**HOW TO USE**

- It is first recommended to **have your computer volume at around 20%** in order for the sounds to be best understood.
- On one device run the "LiveTranslation.java" file, and after it loads run the "Speaker.java" file on the other device.
- The "Speaker.java" file will then prompt you on what you would like to say.
- Rules: not case-sensitive, most punctuation that could be used in shell commands are allowed

**HOW IT WORKS**

- **Timing:**
  - The translator is constantly listening for beeps
  - A dot beeps for 120ms while a dash beeps for 360ms, between each dot and each dash there is a 120ms of silence
  - Between each letter there is 360ms of silence in order for the computer to recognize when one letter ends and another begins
  - Between each word there is 840ms of silence in order for the computer to be able to know where to put a space. A space is represented by a "/" character.

- **Listener:**
  - At the start the computer calibrates by listening to background noise for 300ms
  - Then it calculates a threshold by calculating a number that the noise must be over to qualify as an actual signal
  - The program listens for sounds around 800MHz, and then sets a variable for when a beep is occurring, then it determines on whether it's a dot or a dash based on the duration of the beep
  - The default threshold I have set is if the beep is below 240MHz then it is a dot but if it is above it is a dash. I chose this number because it is in between 120 and 360

**HOW THIS RELATES TO THE ASSIGNMENT**

- I went for option 2 where I just created something. I went and created a way for 2 devices to communicate both through the OS directly and through text as well. 

- I got this idea from the assignment in class where we came up with a way to communicate outside of text, I thought this would be an interesting way for computers to communicate.